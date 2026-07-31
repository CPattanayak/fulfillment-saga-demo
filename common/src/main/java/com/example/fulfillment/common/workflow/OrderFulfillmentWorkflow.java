package com.example.fulfillment.common.workflow;

import com.example.fulfillment.common.dto.OrderRequest;
import com.example.fulfillment.common.dto.OrderResult;
import com.example.fulfillment.common.dto.OrderStatus;
import io.temporal.workflow.QueryMethod;
import io.temporal.workflow.SignalMethod;
import io.temporal.workflow.WorkflowInterface;
import io.temporal.workflow.WorkflowMethod;

@WorkflowInterface
public interface OrderFulfillmentWorkflow {

    @WorkflowMethod
    OrderResult fulfillOrder(OrderRequest request);

    /** Customer or CS-initiated cancellation. Honoured at the next safe checkpoint. */
    @SignalMethod
    void cancelOrder(String reason);

    /** Synchronous payment provider still uses this for out-of-band dispute/chargeback events. */
    @SignalMethod
    void paymentEventReceived(String eventType, String payload);

    @QueryMethod
    OrderStatus getStatus();
}
