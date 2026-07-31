package com.example.fulfillment.common.activities;

import com.example.fulfillment.common.dto.Address;
import com.example.fulfillment.common.dto.ShipmentInfo;
import com.example.fulfillment.common.dto.WarehouseAllocation;
import io.temporal.activity.ActivityInterface;
import io.temporal.activity.ActivityMethod;

@ActivityInterface
public interface ShipmentActivities {

    // One shipment per warehouse allocation -- called once per split.
    @ActivityMethod
    ShipmentInfo createShipment(String orderId, WarehouseAllocation allocation, Address shippingAddress);

    // Compensating action.
    @ActivityMethod
    void cancelShipment(String shipmentId);
}
