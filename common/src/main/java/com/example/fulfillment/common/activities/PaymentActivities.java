package com.example.fulfillment.common.activities;

import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface PaymentActivities {

    // Synchronous charge -- blocks until the payment gateway returns an authoritative result.
    // Throws a non-retryable ApplicationFailure on a hard decline (do not retry a decline),
    // and lets Temporal retry on transient gateway errors per the activity's RetryOptions.
    @ActivityMethod
    String chargeCustomer(String orderId, String customerId, double amount, String paymentMethodToken);

    // Compensating action.
    @ActivityMethod
    void refundPayment(String paymentId);
}
