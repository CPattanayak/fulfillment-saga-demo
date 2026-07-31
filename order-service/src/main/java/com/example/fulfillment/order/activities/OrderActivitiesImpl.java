package com.example.fulfillment.order.activities;

import com.example.fulfillment.common.activities.OrderActivities;
import com.example.fulfillment.common.dto.OrderRequest;
import com.example.fulfillment.order.entity.OrderEntity;
import com.example.fulfillment.order.repository.OrderRepository;
import io.temporal.failure.ApplicationFailure;
import org.springframework.stereotype.Component;

@Component
public class OrderActivitiesImpl implements OrderActivities {

    private final OrderRepository orderRepository;

    public OrderActivitiesImpl(OrderRepository orderRepository) {
        this.orderRepository = orderRepository;
    }

    @Override
    public void validateOrder(OrderRequest request) {
        if (request.getItems() == null || request.getItems().isEmpty()) {
            // Non-retryable: retrying an empty-cart order will never succeed.
            throw ApplicationFailure.newNonRetryableFailure("Order has no items", "InvalidOrder");
        }
        if (request.getTotalAmount() <= 0) {
            throw ApplicationFailure.newNonRetryableFailure("Order total must be positive", "InvalidOrder");
        }
        orderRepository.save(new OrderEntity(
            request.getOrderId(), request.getCustomerId(), request.getIdempotencyKey(),
            request.getTotalAmount(), "VALIDATED"));
    }

    @Override
    public void persistOrderStatus(String orderId, String status) {
        orderRepository.findById(orderId).ifPresent(order -> {
            order.setStatus(status);
            orderRepository.save(order);
        });
    }
}
