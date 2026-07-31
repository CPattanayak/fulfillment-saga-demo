package com.example.fulfillment.common.dto;

public enum OrderStatus {
    CREATED,
    VALIDATED,
    WAREHOUSES_ALLOCATED,
    INVENTORY_RESERVED,
    PAYMENT_CAPTURED,
    SHIPMENTS_CREATED,
    COMPLETED,
    CANCELLING,
    CANCELLED,
    FAILED
}
