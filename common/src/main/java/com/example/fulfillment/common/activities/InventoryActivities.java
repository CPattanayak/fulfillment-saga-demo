package com.example.fulfillment.common.activities;

import com.example.fulfillment.common.dto.Address;
import com.example.fulfillment.common.dto.OrderItem;
import com.example.fulfillment.common.dto.WarehouseAllocation;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

import java.util.List;

@ActivityInterface
public interface InventoryActivities {

    // Greedily assigns items to the nearest warehouse(s) that can serve them.
    // Returns more than one allocation when no single warehouse holds full stock --
    // this is what triggers a split shipment downstream.
    @ActivityMethod
    List<WarehouseAllocation> allocateWarehouses(String orderId, List<OrderItem> items, Address shippingAddress);

    // Reserves stock for one warehouse allocation. Writes an authoritative decrement to
    // Postgres and a mirror reservation key in the cache (Redis/Infinispan/Ignite) with a TTL,
    // so a reservation that is never confirmed self-heals without a compensating call.
    // Returns a reservation id.
    @ActivityMethod
    String reserveInventory(String orderId, WarehouseAllocation allocation);

    // Called after payment succeeds -- removes the TTL safety-net key, decrement is now final.
    @ActivityMethod
    void confirmReservation(String reservationId);

    // Compensating action: restores quantities in Postgres and clears the cache key.
    @ActivityMethod
    void releaseInventory(String reservationId);
}
