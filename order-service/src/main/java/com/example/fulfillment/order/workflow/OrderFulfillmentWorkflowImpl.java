package com.example.fulfillment.order.workflow;

import com.example.fulfillment.common.activities.*;
import com.example.fulfillment.common.dto.*;
import com.example.fulfillment.common.workflow.OrderFulfillmentWorkflow;
import io.temporal.activity.ActivityOptions;
import io.temporal.common.RetryOptions;
import io.temporal.workflow.Workflow;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

public class OrderFulfillmentWorkflowImpl implements OrderFulfillmentWorkflow {

    private static final ActivityOptions DEFAULT_OPTIONS = ActivityOptions.newBuilder()
        .setStartToCloseTimeout(Duration.ofSeconds(15))
        .setRetryOptions(RetryOptions.newBuilder()
            .setInitialInterval(Duration.ofMillis(500))
            .setBackoffCoefficient(2.0)
            .setMaximumInterval(Duration.ofSeconds(10))
            .setMaximumAttempts(5)
            .build())
        .build();

    // Payment gets its own, tighter policy: fewer retries, since a synchronous gateway call
    // that fails is usually a hard decline, not a transient blip.
    private static final ActivityOptions PAYMENT_OPTIONS = ActivityOptions.newBuilder()
        .setStartToCloseTimeout(Duration.ofSeconds(10))
        .setRetryOptions(RetryOptions.newBuilder()
            .setInitialInterval(Duration.ofMillis(300))
            .setBackoffCoefficient(2.0)
            .setMaximumAttempts(3)
            .build())
        .build();

    private final OrderActivities orderActivities = Workflow.newActivityStub(OrderActivities.class, DEFAULT_OPTIONS);
    private final InventoryActivities inventoryActivities = Workflow.newActivityStub(InventoryActivities.class, DEFAULT_OPTIONS);
    private final PaymentActivities paymentActivities = Workflow.newActivityStub(PaymentActivities.class, PAYMENT_OPTIONS);
    private final ShipmentActivities shipmentActivities = Workflow.newActivityStub(ShipmentActivities.class, DEFAULT_OPTIONS);
    private final NotificationActivities notificationActivities = Workflow.newActivityStub(NotificationActivities.class, DEFAULT_OPTIONS);

    private volatile boolean cancelRequested = false;
    private volatile String cancelReason;
    private OrderStatus status = OrderStatus.CREATED;

    @Override
    public OrderResult fulfillOrder(OrderRequest request) {
        List<WarehouseAllocation> allocations = new ArrayList<>();
        List<String> reservationIds = new ArrayList<>();
        String paymentId = null;
        List<String> shipmentIds = new ArrayList<>();

        try {
            orderActivities.validateOrder(request);
            status = OrderStatus.VALIDATED;
            checkCancelled();

            // 1. Allocate across one or more warehouses (drives split shipments).
            allocations = inventoryActivities.allocateWarehouses(
                request.getOrderId(), request.getItems(), request.getShippingAddress());
            status = OrderStatus.WAREHOUSES_ALLOCATED;
            checkCancelled();

            // 2. Reserve stock per allocation. Each reservation is cache-backed with a TTL,
            //    so if this workflow crashes mid-way the reservation self-expires even
            //    without an explicit release call.
            for (WarehouseAllocation allocation : allocations) {
                String reservationId = inventoryActivities.reserveInventory(request.getOrderId(), allocation);
                allocation.setReservationId(reservationId);
                reservationIds.add(reservationId);
            }
            status = OrderStatus.INVENTORY_RESERVED;
            checkCancelled();

            // 3. Synchronous payment charge -- blocks until the gateway responds.
            paymentId = paymentActivities.chargeCustomer(
                request.getOrderId(), request.getCustomerId(), request.getTotalAmount(), request.getPaymentMethodToken());
            status = OrderStatus.PAYMENT_CAPTURED;

            // Payment succeeded: confirm reservations (drops the TTL safety net, decrement is final).
            for (String reservationId : reservationIds) {
                inventoryActivities.confirmReservation(reservationId);
            }
            checkCancelled();

            // 4. One shipment per warehouse allocation.
            for (WarehouseAllocation allocation : allocations) {
                ShipmentInfo shipment = shipmentActivities.createShipment(
                    request.getOrderId(), allocation, request.getShippingAddress());
                shipmentIds.add(shipment.getShipmentId());
            }
            status = OrderStatus.SHIPMENTS_CREATED;

            notificationActivities.notifyOrderConfirmed(request.getCustomerId(), request.getOrderId(), shipmentIds);
            status = OrderStatus.COMPLETED;
            orderActivities.persistOrderStatus(request.getOrderId(), status.name());
            return OrderResult.success(request.getOrderId(), shipmentIds);

        } catch (Exception e) {
            // Compensate only what actually succeeded, in reverse order.
            for (String shipmentId : shipmentIds) {
                shipmentActivities.cancelShipment(shipmentId);
            }
            if (paymentId != null) {
                paymentActivities.refundPayment(paymentId);
            }
            for (String reservationId : reservationIds) {
                inventoryActivities.releaseInventory(reservationId);
            }

            boolean wasCancelled = cancelRequested;
            status = wasCancelled ? OrderStatus.CANCELLED : OrderStatus.FAILED;
            orderActivities.persistOrderStatus(request.getOrderId(), status.name());

            String reason = wasCancelled ? cancelReason : e.getMessage();
            if (wasCancelled) {
                notificationActivities.notifyOrderCancelled(request.getCustomerId(), request.getOrderId(), reason);
            } else {
                notificationActivities.notifyOrderFailed(request.getCustomerId(), request.getOrderId(), reason);
            }
            return OrderResult.failure(request.getOrderId(), reason);
        }
    }

    @Override
    public void cancelOrder(String reason) {
        this.cancelRequested = true;
        this.cancelReason = reason;
        this.status = OrderStatus.CANCELLING;
    }

    @Override
    public void paymentEventReceived(String eventType, String payload) {
        // Hook for async gateway callbacks (disputes, chargebacks) that arrive after
        // the synchronous charge already completed -- logged/handled out of band of the saga.
        Workflow.getLogger(OrderFulfillmentWorkflowImpl.class)
            .info("Received payment event {} for order (async, post-completion)", eventType);
    }

    @Override
    public OrderStatus getStatus() {
        return status;
    }

    private void checkCancelled() {
        if (cancelRequested) {
            throw Workflow.wrap(new OrderCancelledException(cancelReason));
        }
    }

    static class OrderCancelledException extends RuntimeException {
        OrderCancelledException(String reason) {
            super("Order cancelled: " + reason);
        }
    }
}
