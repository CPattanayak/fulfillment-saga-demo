package com.example.fulfillment.common.dto;

import java.io.Serializable;
import java.util.List;

public class OrderResult implements Serializable {
    private String orderId;
    private boolean success;
    private String message;
    private List<String> shipmentIds;

    public OrderResult() {}

    public static OrderResult success(String orderId, List<String> shipmentIds) {
        OrderResult r = new OrderResult();
        r.orderId = orderId;
        r.success = true;
        r.shipmentIds = shipmentIds;
        r.message = "Order fulfilled";
        return r;
    }

    public static OrderResult failure(String orderId, String message) {
        OrderResult r = new OrderResult();
        r.orderId = orderId;
        r.success = false;
        r.message = message;
        return r;
    }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public boolean isSuccess() { return success; }
    public void setSuccess(boolean success) { this.success = success; }
    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }
    public List<String> getShipmentIds() { return shipmentIds; }
    public void setShipmentIds(List<String> shipmentIds) { this.shipmentIds = shipmentIds; }
}
