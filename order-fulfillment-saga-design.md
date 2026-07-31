# Order fulfillment: microservices + Temporal saga design

Stack: Spring Boot (Java), Temporal (workflow orchestration), PostgreSQL (one database per service).

## 1. Services

| Service | Responsibility | Owns (Postgres DB) |
|---|---|---|
| `order-service` | Accepts orders, exposes REST API, starts/queries the Temporal workflow, owns order state | `order_db` |
| `inventory-service` | Stock check, reservation, release; nearest-warehouse selection | `inventory_db` |
| `payment-service` | Charge, refund, idempotent payment records | `payment_db` |
| `shipment-service` | Creates shipment, books carrier, cancels shipment | `shipment_db` |
| `notification-service` | Sends order confirmation / failure emails, SMS, push | `notification_db` (delivery log only) |
| `temporal-worker` (can be embedded per service or standalone) | Hosts the workflow definition + activity implementations | none (state lives in Temporal's own Postgres-backed persistence store, separate cluster from business DBs) |

Each service is a standalone Spring Boot app: a thin REST/gRPC layer for synchronous reads (e.g. "get order status"), plus a Temporal **activity worker** that the workflow calls into. `order-service` also hosts the **workflow client** that starts the saga.

Temporal itself needs its own Postgres (or Cassandra) instance for workflow history — keep this separate from the business databases above; it's infrastructure, not a service you write.

## 2. Why Temporal for the saga

Classic choreography/orchestration sagas (a chain of Kafka events + manual compensation handlers) get hard to reason about once you have retries, timeouts, and partial failures across five services. Temporal gives you:

- Durable execution: the workflow's state survives worker crashes / deploys — it resumes exactly where it left off.
- Built-in retry policies per activity (exponential backoff, max attempts).
- Compensation is just code — on failure, call the compensating activities in reverse order inside a `try/catch`, no separate saga coordinator to build.
- Signals for external events after the workflow has started (payment webhook callback, cancellation request).
- Native visibility into every in-flight order (Temporal Web UI) — critical at millions of orders/day for debugging stuck orders.

## 3. The saga workflow

```java
@WorkflowInterface
public interface OrderFulfillmentWorkflow {

    @WorkflowMethod
    OrderResult fulfillOrder(OrderRequest request);

    @SignalMethod
    void cancelOrder(String reason);

    @SignalMethod
    void paymentWebhookReceived(PaymentResult result);

    @QueryMethod
    OrderStatus getStatus();
}
```

```java
public class OrderFulfillmentWorkflowImpl implements OrderFulfillmentWorkflow {

    private final OrderActivities orderActivities = Workflow.newActivityStub(
        OrderActivities.class,
        ActivityOptions.newBuilder()
            .setStartToCloseTimeout(Duration.ofSeconds(10))
            .setRetryOptions(RetryOptions.newBuilder()
                .setMaximumAttempts(5)
                .setBackoffCoefficient(2.0)
                .build())
            .build());

    private final InventoryActivities inventoryActivities = Workflow.newActivityStub(InventoryActivities.class, defaultOptions());
    private final PaymentActivities paymentActivities = Workflow.newActivityStub(PaymentActivities.class, paymentOptions());
    private final ShipmentActivities shipmentActivities = Workflow.newActivityStub(ShipmentActivities.class, defaultOptions());
    private final NotificationActivities notificationActivities = Workflow.newActivityStub(NotificationActivities.class, defaultOptions());

    private volatile boolean cancelRequested = false;
    private OrderStatus status = OrderStatus.CREATED;

    @Override
    public OrderResult fulfillOrder(OrderRequest request) {
        String reservationId = null;
        String paymentId = null;
        String shipmentId = null;

        try {
            orderActivities.validateOrder(request);
            status = OrderStatus.VALIDATED;
            checkCancelled();

            String warehouseId = inventoryActivities.selectNearestWarehouse(request.getItems(), request.getShippingAddress());
            reservationId = inventoryActivities.reserveInventory(request.getItems(), warehouseId);
            status = OrderStatus.INVENTORY_RESERVED;
            checkCancelled();

            paymentId = paymentActivities.chargeCustomer(request.getCustomerId(), request.getTotalAmount());
            status = OrderStatus.PAYMENT_CAPTURED;
            checkCancelled();

            shipmentId = shipmentActivities.createShipment(request.getOrderId(), warehouseId, request.getShippingAddress());
            status = OrderStatus.SHIPMENT_CREATED;

            notificationActivities.notifyOrderConfirmed(request.getCustomerId(), request.getOrderId());
            status = OrderStatus.COMPLETED;
            return OrderResult.success(request.getOrderId(), shipmentId);

        } catch (Exception e) {
            // Compensate in reverse order — only undo what actually succeeded
            if (shipmentId != null) shipmentActivities.cancelShipment(shipmentId);
            if (paymentId != null) paymentActivities.refundPayment(paymentId);
            if (reservationId != null) inventoryActivities.releaseInventory(reservationId);

            status = OrderStatus.CANCELLED;
            notificationActivities.notifyOrderFailed(request.getCustomerId(), request.getOrderId(), e.getMessage());
            return OrderResult.failure(request.getOrderId(), e.getMessage());
        }
    }

    @Override
    public void cancelOrder(String reason) {
        cancelRequested = true;
    }

    @Override
    public void paymentWebhookReceived(PaymentResult result) {
        // used when payment is async (e.g. 3DS redirect) — unblocks Workflow.await() in chargeCustomer step
    }

    private void checkCancelled() {
        if (cancelRequested) throw new OrderCancelledException("Customer requested cancellation");
    }

    @Override
    public OrderStatus getStatus() {
        return status;
    }
}
```

Key points:
- Every external side effect (DB write, payment call, carrier API call) lives in an **activity**, never inline in the workflow method — workflow code must stay deterministic (no direct DB/HTTP calls, no `System.currentTimeMillis()`, no random UUIDs — Temporal replays this method on every worker restart).
- `cancelOrder` is a **signal**: the customer/CS agent calls a `POST /orders/{id}/cancel` on `order-service`, which sends a Temporal signal to the running workflow rather than mutating a database row directly. The workflow checks `cancelRequested` at each safe checkpoint and unwinds via the same compensation path.
- `paymentWebhookReceived` is how you handle async payment providers (3D Secure, bank redirects) without polling — the activity blocks on `Workflow.await()` until the signal arrives or a timeout fires.

## 4. Handling payment failures specifically

Two failure modes, two different treatments:

1. **Transient failures** (gateway timeout, rate limit) — handled by the activity's `RetryOptions` automatically; Temporal retries with backoff, workflow code doesn't see it.
2. **Terminal failures** (card declined, insufficient funds) — the `chargeCustomer` activity should throw a non-retryable `ApplicationFailure` (Temporal supports marking exceptions as non-retryable) so it fails fast into the `catch` block and triggers compensation (release inventory) + a "payment failed" notification, instead of retrying a decline 5 times.

```java
if (declineReason.isTerminal()) {
    throw ApplicationFailure.newNonRetryableFailure(declineReason.getMessage(), "PaymentDeclined");
}
```

## 5. Postgres schema highlights

**`inventory_db`** — the hot path at scale. Use optimistic locking with a version column to avoid lock contention under high concurrency:

```sql
CREATE TABLE warehouse_stock (
    warehouse_id UUID NOT NULL,
    sku          TEXT NOT NULL,
    available_qty INT NOT NULL,
    reserved_qty  INT NOT NULL DEFAULT 0,
    version       INT NOT NULL DEFAULT 0,
    PRIMARY KEY (warehouse_id, sku)
);

CREATE TABLE reservations (
    reservation_id UUID PRIMARY KEY,
    order_id       UUID NOT NULL,
    warehouse_id   UUID NOT NULL,
    status         TEXT NOT NULL, -- RESERVED, RELEASED, CONFIRMED
    created_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
```

Reservation update:
```sql
UPDATE warehouse_stock
SET available_qty = available_qty - :qty,
    reserved_qty  = reserved_qty + :qty,
    version = version + 1
WHERE warehouse_id = :wid AND sku = :sku
  AND available_qty >= :qty AND version = :expectedVersion;
-- 0 rows updated => retry or fail fast, don't take a row lock and block others
```

For nearest-warehouse selection, add PostGIS to `inventory_db` and store warehouse lat/long; query with `ST_Distance` ordered ascending, filtered to warehouses that have all SKUs in stock.

**`order_db`**:
```sql
CREATE TABLE orders (
    order_id     UUID PRIMARY KEY,
    customer_id  UUID NOT NULL,
    status       TEXT NOT NULL,
    total_amount NUMERIC(12,2) NOT NULL,
    idempotency_key TEXT UNIQUE NOT NULL,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
```
`idempotency_key` (from the client, e.g. a UUID generated on "place order" button click) prevents double-submission from creating two workflows — `order-service` checks this before calling `WorkflowClient.start(...)`, using the order ID itself as the Temporal **workflow ID**, which Temporal also deduplicates on.

## 6. Scaling to millions of orders/day

Millions/day averages ~12-35 orders/sec, but retail traffic is spiky (flash sales can be 50-100x average) — design for the peak, not the average.

- **Stateless services, horizontal scaling.** `order-service`, `inventory-service`, etc. are stateless Spring Boot pods behind a load balancer / API gateway — scale pods, not code.
- **Temporal workers scale independently of the workflow count.** Add more worker pods per task queue (e.g. a dedicated `inventory-task-queue`) to absorb activity throughput without touching workflow logic.
- **Postgres**: PgBouncer (or RDS Proxy) for connection pooling — Postgres connections are expensive, and thousands of pods opening direct connections will exhaust `max_connections`. Read replicas for read-heavy inventory checks; the reservation write itself stays on the primary. Partition high-volume tables (`reservations`, `orders`) by date or hash on `order_id` once single-table size becomes a bottleneck.
- **Avoid `SELECT ... FOR UPDATE` on hot rows** (e.g. a single popular SKU) — prefer the optimistic-locking/version-column pattern above, or `SELECT ... FOR UPDATE SKIP LOCKED` if you must lock, so waiting transactions don't queue behind each other.
- **Async fan-out for non-critical-path work.** Notification isn't part of the saga's correctness — consider making `notifyOrderConfirmed` fire-and-forget via a Kafka event rather than a blocking Temporal activity, so a flaky email provider never affects order latency.
- **Temporal's own persistence store** (its Postgres/Cassandra backend) needs to be sized and scaled separately from your business databases — at high workflow volume this becomes its own capacity-planning exercise.
- **Backpressure at the API gateway**: rate-limit or queue order submissions ahead of `order-service` during flash-sale spikes rather than letting the saga layer absorb unbounded concurrent workflow starts.

## 7. Open questions to resolve before implementation

- Split shipments: does an order ever get fulfilled from more than one warehouse if no single warehouse has full stock? If yes, the workflow needs a child-workflow-per-shipment pattern.
- Payment provider: synchronous (Stripe-style, immediate result) vs asynchronous (3DS redirect) changes whether `chargeCustomer` blocks-and-polls or waits on the `paymentWebhookReceived` signal.
- SLA for "reserve inventory" — how long can stock sit reserved before payment completes, before it auto-releases back to available? (Suggest a Temporal timer inside the workflow, not a separate cron job.)
