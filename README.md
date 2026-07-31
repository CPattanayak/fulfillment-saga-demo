# Order fulfillment saga -- reference implementation

Spring Boot + Temporal + PostgreSQL + Redis, matching the design in
`order-fulfillment-saga-design.md` (from the earlier conversation), updated with:

- **Cache-backed inventory reservations with TTL** (Redis by default; the cache access is
  isolated behind `RedisConfig` + a handful of calls in `InventoryActivitiesImpl`, so it's a
  small swap to Infinispan's `RemoteCacheManager` or Ignite's `IgniteCache` instead).
- **Synchronous payment provider** -- `chargeCustomer` blocks on the gateway call and returns
  before the activity completes; no webhook polling in the happy path.
- **Split shipments** -- `allocateWarehouses` returns more than one `WarehouseAllocation` when
  no single warehouse has full stock, and the workflow creates one shipment per allocation.

This is a runnable **scaffold**, not a polished production system -- it's meant to be a
concrete starting point you build on, not something to deploy as-is. In particular it hasn't
been compiled/tested in this environment (no Maven Central access here), so expect to fix the
odd typo on first `mvn` run.

## Project layout

```
common/                Shared DTOs, the OrderFulfillmentWorkflow interface, and all
                        @ActivityInterface contracts -- every service depends on this.
order-service/         REST API (place/cancel/status), owns the workflow definition,
                        order_db (Postgres).
inventory-service/     Warehouse allocation, reservation (Postgres + Redis TTL),
                        expiry listener + reconciliation sweep, inventory_db.
payment-service/       Synchronous charge/refund, payment_db.
shipment-service/      Per-allocation shipment creation/cancellation, shipment_db.
notification-service/  Order confirmation / failure / cancellation notifications (stateless).
docker-compose.yml     Postgres (all 4 business DBs), Redis, Temporal server + Web UI.
```

## How the pieces fit together

Every service is an independent Spring Boot application. Each one:
1. Exposes only the REST endpoints it needs (`order-service` has the customer-facing API;
   the others currently have none -- they're pure Temporal activity workers).
2. Runs a Temporal `Worker` polling the **same task queue** (`order-fulfillment-task-queue`),
   registering only the activities it owns. Temporal routes each activity task to whichever
   worker on that queue has it registered -- you do not need one task queue per service.
3. Owns its own Postgres database. No service reads another service's tables directly.

`order-service` additionally hosts the `OrderFulfillmentWorkflowImpl` -- the workflow
definition itself lives with the service that starts it, which is the conventional Temporal
project layout.

## Running it locally

```bash
# 1. Infrastructure
docker compose up -d

# 2. Build (from the repo root)
mvn clean install

# 3. Run each service in its own terminal
mvn -pl order-service spring-boot:run
mvn -pl inventory-service spring-boot:run
mvn -pl payment-service spring-boot:run
mvn -pl shipment-service spring-boot:run
mvn -pl notification-service spring-boot:run
```

Temporal Web UI: http://localhost:8088 -- watch workflows execute step by step, inspect
retries, and see compensation activities fire on a forced failure.

## Try it

```bash
curl -X POST http://localhost:8081/orders \
  -H "Content-Type: application/json" \
  -d '{
    "customerId": "cust-1",
    "idempotencyKey": "demo-key-1",
    "items": [
      {"sku": "SKU-1001", "quantity": 5, "unitPrice": 20.0},
      {"sku": "SKU-1002", "quantity": 3, "unitPrice": 15.0}
    ],
    "shippingAddress": {
      "line1": "MG Road", "city": "Bengaluru", "country": "IN",
      "latitude": 12.97, "longitude": 77.59
    },
    "totalAmount": 145.0,
    "paymentMethodToken": "tok_test_visa"
  }'
```

With the seed data in `inventory-service`'s migration, SKU-1002 is out of stock at the
Bengaluru warehouse -- this order will allocate across Bengaluru *and* Mumbai/Delhi and
produce two shipments, exercising the split-shipment path.

```bash
curl http://localhost:8081/orders/{orderId}/status
curl -X POST http://localhost:8081/orders/{orderId}/cancel -d '"Changed my mind"' -H "Content-Type: application/json"
```

## What's deliberately left as a stub

- **Real payment gateway** -- `payment.gateway.url` is blank by default, which routes through
  a local simulator (declines only on a missing token or an absurd amount). Point it at a real
  provider and implement its actual request/response shape in `callRealGateway`.
- **Real carrier integration** -- `ShipmentActivitiesImpl.selectCarrier` is a placeholder;
  swap in real rate-shopping/label-generation calls.
- **Auth** -- no authentication/authorization on any endpoint; add whatever your gateway layer
  normally provides.
- **Child workflows for very large split shipments** -- the current implementation loops over
  allocations inline in the parent workflow, which is fine for 2-3 warehouses. If splits can
  routinely span many warehouses, consider a child workflow per allocation so they can
  progress/retry independently.
