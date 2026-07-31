package com.example.fulfillment.inventory.repository;

import com.example.fulfillment.inventory.entity.ReservationEntity;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

public interface ReservationRepository extends JpaRepository<ReservationEntity, String> {
    List<ReservationEntity> findByStatusAndExpiresAtBefore(String status, Instant cutoff);
}
