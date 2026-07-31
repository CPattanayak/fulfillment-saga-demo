package com.example.fulfillment.common.activities;

import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

import java.util.List;

@ActivityInterface
public interface NotificationActivities {

    @ActivityMethod
    void notifyOrderConfirmed(String customerId, String orderId, List<String> shipmentIds);

    @ActivityMethod
    void notifyOrderFailed(String customerId, String orderId, String reason);

    @ActivityMethod
    void notifyOrderCancelled(String customerId, String orderId, String reason);
}
