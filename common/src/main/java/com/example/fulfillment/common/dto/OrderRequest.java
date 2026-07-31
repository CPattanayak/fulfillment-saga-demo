package com.example.fulfillment.common.dto;

import java.io.Serializable;
import java.util.List;

public class OrderRequest implements Serializable {
    private String orderId;
    private String customerId;
    private String idempotencyKey;
    private List<OrderItem> items;
    private Address shippingAddress;
    private double totalAmount;
    private String paymentMethodToken;

    public OrderRequest() {}

    public OrderRequest(String orderId, String customerId, String idempotencyKey, List<OrderItem> items,
                         Address shippingAddress, double totalAmount, String paymentMethodToken) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.items = items;
        this.shippingAddress = shippingAddress;
        this.totalAmount = totalAmount;
        this.paymentMethodToken = paymentMethodToken;
    }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public List<OrderItem> getItems() { return items; }
    public void setItems(List<OrderItem> items) { this.items = items; }
    public Address getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(Address shippingAddress) { this.shippingAddress = shippingAddress; }
    public double getTotalAmount() { return totalAmount; }
    public void setTotalAmount(double totalAmount) { this.totalAmount = totalAmount; }
    public String getPaymentMethodToken() { return paymentMethodToken; }
    public void setPaymentMethodToken(String paymentMethodToken) { this.paymentMethodToken = paymentMethodToken; }
}
