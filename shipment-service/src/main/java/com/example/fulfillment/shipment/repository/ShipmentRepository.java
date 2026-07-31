package com.example.fulfillment.shipment.repository;

import com.example.fulfillment.shipment.entity.ShipmentEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ShipmentRepository extends JpaRepository<ShipmentEntity, String> {
}
