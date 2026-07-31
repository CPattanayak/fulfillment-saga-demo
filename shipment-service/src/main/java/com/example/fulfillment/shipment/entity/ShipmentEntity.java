package com.example.fulfillment.shipment.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

@Entity
@Table(name = "shipments")
public class ShipmentEntity {

    @Id
    private String shipmentId;

    private String orderId;
    private String warehouseId;
    private String carrier;
    private String trackingNumber;
    private String status; // CREATED, CANCELLED
    private Instant createdAt = Instant.now();

    public ShipmentEntity() {}

    public ShipmentEntity(String shipmentId, String orderId, String warehouseId, String carrier,
                           String trackingNumber, String status) {
        this.shipmentId = shipmentId;
        this.orderId = orderId;
        this.warehouseId = warehouseId;
        this.carrier = carrier;
        this.trackingNumber = trackingNumber;
        this.status = status;
    }

    public String getShipmentId() { return shipmentId; }
    public void setShipmentId(String shipmentId) { this.shipmentId = shipmentId; }
    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getCarrier() { return carrier; }
    public void setCarrier(String carrier) { this.carrier = carrier; }
    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public Instant getCreatedAt() { return createdAt; }
}
