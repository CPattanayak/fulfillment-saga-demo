package com.example.fulfillment.inventory.listener;

import com.example.fulfillment.inventory.activities.InventoryActivitiesImpl;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.stereotype.Component;

// Fires when a "reservation:{id}" key's TTL lapses in the cache without ever being
// confirmed (payment never completed, workflow crashed, etc). This is the self-healing
// path: nobody has to remember to call releaseInventory -- the cache does it for us.
@Component
public class ReservationExpiryListener implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(ReservationExpiryListener.class);
    private final InventoryActivitiesImpl inventoryActivities;

    public ReservationExpiryListener(InventoryActivitiesImpl inventoryActivities) {
        this.inventoryActivities = inventoryActivities;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        String expiredKey = new String(message.getBody());
        if (!expiredKey.startsWith("reservation:")) return;

        String reservationId = expiredKey.substring("reservation:".length());
        log.warn("Reservation {} expired without confirmation -- releasing stock", reservationId);
        try {
            inventoryActivities.releaseInventory(reservationId);
        } catch (Exception e) {
            log.error("Failed to auto-release expired reservation {}, the scheduled sweep will retry", reservationId, e);
        }
    }
}
