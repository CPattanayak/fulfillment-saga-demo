package com.example.fulfillment.shipment.activities;

import com.example.fulfillment.common.activities.ShipmentActivities;
import com.example.fulfillment.common.dto.Address;
import com.example.fulfillment.common.dto.ShipmentInfo;
import com.example.fulfillment.common.dto.WarehouseAllocation;
import com.example.fulfillment.shipment.entity.ShipmentEntity;
import com.example.fulfillment.shipment.repository.ShipmentRepository;
import org.springframework.stereotype.Component;

import java.util.UUID;

@Component
public class ShipmentActivitiesImpl implements ShipmentActivities {

    private final ShipmentRepository shipmentRepository;

    public ShipmentActivitiesImpl(ShipmentRepository shipmentRepository) {
        this.shipmentRepository = shipmentRepository;
    }

    @Override
    public ShipmentInfo createShipment(String orderId, WarehouseAllocation allocation, Address shippingAddress) {
        // Called once per warehouse allocation -- an order with two allocations
        // (see InventoryActivities.allocateWarehouses) produces two independent shipments,
        // each with its own carrier booking and tracking number.
        String shipmentId = UUID.randomUUID().toString();
        String carrier = selectCarrier(shippingAddress);
        String trackingNumber = carrier.toUpperCase() + "-" + shipmentId.substring(0, 8).toUpperCase();

        shipmentRepository.save(new ShipmentEntity(
            shipmentId, orderId, allocation.getWarehouseId(), carrier, trackingNumber, "CREATED"));

        return new ShipmentInfo(shipmentId, allocation.getWarehouseId(), carrier, trackingNumber);
    }

    @Override
    public void cancelShipment(String shipmentId) {
        shipmentRepository.findById(shipmentId).ifPresent(shipment -> {
            shipment.setStatus("CANCELLED");
            shipmentRepository.save(shipment);
            // In production: call the carrier's cancel/void label API here too.
        });
    }

    private String selectCarrier(Address address) {
        // Placeholder rate-shopping -- swap for a real multi-carrier rate comparison call
        // (cheapest/fastest carrier for this address + package weight).
        return "IN".equalsIgnoreCase(address.getCountry()) ? "local-courier" : "dhl";
    }
}
