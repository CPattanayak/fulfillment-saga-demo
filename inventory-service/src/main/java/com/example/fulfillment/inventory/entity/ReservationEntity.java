package com.example.fulfillment.inventory.entity;

import jakarta.persistence.*;
import java.time.Instant;

// Authoritative record of a reservation. The Redis (or Infinispan/Ignite) key is only a
// lightweight TTL trigger -- this row is what the expiry listener and the scheduled
// reconciliation sweep both read to know what stock to restore.
@Entity
@Table(name = "reservations")
public class ReservationEntity {

    @Id
    private String reservationId;

    private String orderId;
    private String warehouseId;

    @Column(columnDefinition = "TEXT")
    private String itemsJson; // serialized List<OrderItem>

    private String status; // RESERVED, CONFIRMED, RELEASED

    private Instant createdAt = Instant.now();
    private Instant expiresAt;

    public ReservationEntity() {}

    public String getReservationId() { return reservationId; }
    public void setReservationId(String reservationId) { this.reservationId = reservationId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getItemsJson() { return itemsJson; }
    public void setItemsJson(String itemsJson) { this.itemsJson = itemsJson; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getExpiresAt() { return expiresAt; }
    public void setExpiresAt(Instant expiresAt) { this.expiresAt = expiresAt; }
}
