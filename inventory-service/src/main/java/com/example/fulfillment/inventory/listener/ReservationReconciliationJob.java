package com.example.fulfillment.inventory.listener;

import com.example.fulfillment.inventory.activities.InventoryActivitiesImpl;
import com.example.fulfillment.inventory.entity.ReservationEntity;
import com.example.fulfillment.inventory.repository.ReservationRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

// Belt-and-suspenders fallback: Redis keyspace notifications are best-effort (missed on
// failover, not delivered if notify-keyspace-events was ever disabled, etc). This sweep
// catches anything the listener missed by going straight to the authoritative Postgres rows.
@Component
public class ReservationReconciliationJob {

    private static final Logger log = LoggerFactory.getLogger(ReservationReconciliationJob.class);

    private final ReservationRepository reservationRepository;
    private final InventoryActivitiesImpl inventoryActivities;

    public ReservationReconciliationJob(ReservationRepository reservationRepository,
                                         InventoryActivitiesImpl inventoryActivities) {
        this.reservationRepository = reservationRepository;
        this.inventoryActivities = inventoryActivities;
    }

    @Scheduled(fixedDelayString = "${inventory.reconciliation.intervalMs:60000}")
    public void releaseExpiredReservations() {
        List<ReservationEntity> stale = reservationRepository.findByStatusAndExpiresAtBefore("RESERVED", Instant.now());
        for (ReservationEntity reservation : stale) {
            log.warn("Reconciliation sweep releasing stale reservation {}", reservation.getReservationId());
            inventoryActivities.releaseInventory(reservation.getReservationId());
        }
    }
}
