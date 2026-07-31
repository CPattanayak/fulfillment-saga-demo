package com.example.fulfillment.common.dto;

import java.io.Serializable;
import java.util.List;

public class WarehouseAllocation implements Serializable {
    private String warehouseId;
    private List<OrderItem> items;
    private String reservationId;

    public WarehouseAllocation() {}

    public WarehouseAllocation(String warehouseId, List<OrderItem> items) {
        this.warehouseId = warehouseId;
        this.items = items;
    }

    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public List<OrderItem> getItems() { return items; }
    public void setItems(List<OrderItem> items) { this.items = items; }
    public String getReservationId() { return reservationId; }
    public void setReservationId(String reservationId) { this.reservationId = reservationId; }
}
