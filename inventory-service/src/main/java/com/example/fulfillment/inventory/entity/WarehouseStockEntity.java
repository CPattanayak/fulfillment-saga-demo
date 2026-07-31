package com.example.fulfillment.inventory.entity;

import jakarta.persistence.*;

@Entity
@Table(name = "warehouse_stock")
@IdClass(WarehouseStockEntity.StockId.class)
public class WarehouseStockEntity {

    @Id
    private String warehouseId;

    @Id
    private String sku;

    private int availableQty;
    private int reservedQty;

    @Version
    private int version;

    public WarehouseStockEntity() {}

    public String getWarehouseId() { return warehouseId; }
    public void setWarehouseId(String warehouseId) { this.warehouseId = warehouseId; }
    public String getSku() { return sku; }
    public void setSku(String sku) { this.sku = sku; }
    public int getAvailableQty() { return availableQty; }
    public void setAvailableQty(int availableQty) { this.availableQty = availableQty; }
    public int getReservedQty() { return reservedQty; }
    public void setReservedQty(int reservedQty) { this.reservedQty = reservedQty; }
    public int getVersion() { return version; }

    public static class StockId implements java.io.Serializable {
        private String warehouseId;
        private String sku;

        public StockId() {}
        public StockId(String warehouseId, String sku) { this.warehouseId = warehouseId; this.sku = sku; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof StockId)) return false;
            StockId that = (StockId) o;
            return warehouseId.equals(that.warehouseId) && sku.equals(that.sku);
        }

        @Override
        public int hashCode() { return java.util.Objects.hash(warehouseId, sku); }
    }
}
