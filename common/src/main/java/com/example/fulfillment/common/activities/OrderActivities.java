package com.example.fulfillment.common.activities;

import com.example.fulfillment.common.dto.OrderRequest;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface OrderActivities {

    @ActivityMethod
    void validateOrder(OrderRequest request);

    @ActivityMethod
    void persistOrderStatus(String orderId, String status);
}
