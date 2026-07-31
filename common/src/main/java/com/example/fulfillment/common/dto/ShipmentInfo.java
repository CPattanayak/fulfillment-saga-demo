package com.example.fulfillment.common.dto;

import java.io.Serializable;

public class ShipmentInfo implements Serializable {
    private String shipmentId;
    private String warehouseId;
    private String carrier;
    private String trackingNumber;

    public ShipmentInfo() {}

    public ShipmentInfo(String shipmentId, String warehouseId, String carrier, String trackingNumber) {
        this.shipmentId = shipmentId;
        this.warehouseId = warehouseId;
        this.carrier = carrier;
        this.trackingNumber = trackingNumber;
    }

    public String getShipmentId() { return shipmentId; }
    public void setShipmentId(String shipmentId) { this.shipmentId = shipmentId; }
    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getCarrier() { return carrier; }
    public void setCarrier(String carrier) { this.carrier = carrier; }
    public String getTrackingNumber() { return trackingNumber; }
    public void setTrackingNumber(String trackingNumber) { this.trackingNumber = trackingNumber; }
}
