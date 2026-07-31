package com.example.fulfillment.notification.activities;

import com.example.fulfillment.common.activities.NotificationActivities;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.List;

// Stand-in for a real email/SMS/push provider (SES, Twilio, FCM). Kept deliberately simple
// since notification correctness isn't part of the saga's compensation guarantees -- a
// failed notification should never roll back an otherwise-successful order.
@Component
public class NotificationActivitiesImpl implements NotificationActivities {

    private static final Logger log = LoggerFactory.getLogger(NotificationActivitiesImpl.class);

    @Override
    public void notifyOrderConfirmed(String customerId, String orderId, List<String> shipmentIds) {
        log.info("[NOTIFY] Order {} confirmed for customer {} -- shipments: {}", orderId, customerId, shipmentIds);
    }

    @Override
    public void notifyOrderFailed(String customerId, String orderId, String reason) {
        log.info("[NOTIFY] Order {} failed for customer {} -- reason: {}", orderId, customerId, reason);
    }

    @Override
    public void notifyOrderCancelled(String customerId, String orderId, String reason) {
        log.info("[NOTIFY] Order {} cancelled for customer {} -- reason: {}", orderId, customerId, reason);
    }
}
