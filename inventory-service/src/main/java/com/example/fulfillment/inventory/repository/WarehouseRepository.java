package com.example.fulfillment.inventory.repository;

import com.example.fulfillment.inventory.entity.WarehouseEntity;
import org.springframework.data.jpa.repository.JpaRepository;

public interface WarehouseRepository extends JpaRepository<WarehouseEntity, String> {
}
