package com.example.fulfillment.inventory.repository;

import com.example.fulfillment.inventory.entity.WarehouseStockEntity;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WarehouseStockRepository extends JpaRepository<WarehouseStockEntity, WarehouseStockEntity.StockId> {

    List<WarehouseStockEntity> findBySku(String sku);

    Optional<WarehouseStockEntity> findByWarehouseIdAndSku(String warehouseId, String sku);

    // Atomic, lock-free decrement -- fails (0 rows updated) instead of blocking if stock
    // isn't sufficient, so concurrent reservations on a hot SKU don't queue behind a row lock.
    @Modifying
    @Query("UPDATE WarehouseStockEntity s SET s.availableQty = s.availableQty - :qty, " +
           "s.reservedQty = s.reservedQty + :qty " +
           "WHERE s.warehouseId = :warehouseId AND s.sku = :sku AND s.availableQty >= :qty")
    int decrementAvailable(@Param("warehouseId") String warehouseId, @Param("sku") String sku, @Param("qty") int qty);

    @Modifying
    @Query("UPDATE WarehouseStockEntity s SET s.availableQty = s.availableQty + :qty, " +
           "s.reservedQty = s.reservedQty - :qty " +
           "WHERE s.warehouseId = :warehouseId AND s.sku = :sku")
    void restoreAvailable(@Param("warehouseId") String warehouseId, @Param("sku") String sku, @Param("qty") int qty);
}
