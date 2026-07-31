package com.example.fulfillment.order.controller;

import com.example.fulfillment.common.dto.OrderRequest;
import com.example.fulfillment.common.dto.OrderStatus;
import com.example.fulfillment.common.workflow.OrderFulfillmentWorkflow;
import com.example.fulfillment.order.config.TemporalConfig;
import io.temporal.client.WorkflowClient;
import io.temporal.client.WorkflowOptions;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/orders")
public class OrderController {

    private final WorkflowClient workflowClient;

    public OrderController(WorkflowClient workflowClient) {
        this.workflowClient = workflowClient;
    }

    @PostMapping
    public ResponseEntity<String> placeOrder(@RequestBody OrderRequest request) {
        if (request.getOrderId() == null) {
            request.setOrderId(UUID.randomUUID().toString());
        }

        // Workflow ID = order ID: Temporal itself de-duplicates a second start with the
        // same ID (WorkflowIdReusePolicy default rejects a duplicate while one is running),
        // which combined with the idempotency key check gives double-submit protection.
        WorkflowOptions options = WorkflowOptions.newBuilder()
            .setTaskQueue(TemporalConfig.TASK_QUEUE)
            .setWorkflowId("order-" + request.getOrderId())
            .build();

        OrderFulfillmentWorkflow workflow = workflowClient.newWorkflowStub(OrderFulfillmentWorkflow.class, options);

        // Async start: the API returns immediately with 202 + order id. Client polls
        // GET /orders/{id}/status or subscribes to the confirmation notification.
        WorkflowClient.start(workflow::fulfillOrder, request);

        return ResponseEntity.accepted().body(request.getOrderId());
    }

    @GetMapping("/{orderId}/status")
    public ResponseEntity<OrderStatus> getStatus(@PathVariable String orderId) {
        OrderFulfillmentWorkflow workflow = workflowClient.newWorkflowStub(
            OrderFulfillmentWorkflow.class, "order-" + orderId);
        return ResponseEntity.ok(workflow.getStatus());
    }

    @PostMapping("/{orderId}/cancel")
    public ResponseEntity<Void> cancelOrder(@PathVariable String orderId, @RequestBody(required = false) String reason) {
        OrderFulfillmentWorkflow workflow = workflowClient.newWorkflowStub(
            OrderFulfillmentWorkflow.class, "order-" + orderId);
        workflow.cancelOrder(reason != null ? reason : "Customer requested cancellation");
        return ResponseEntity.accepted().build();
    }
}
