package com.example.fulfillment.order.entity;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "orders")
public class OrderEntity {

    @Id
    private String orderId;

    private String customerId;

    @Column(unique = true)
    private String idempotencyKey;

    private String status;

    private double totalAmount;

    private Instant createdAt = Instant.now();

    private Instant updatedAt = Instant.now();

    public OrderEntity() {}

    public OrderEntity(String orderId, String customerId, String idempotencyKey, double totalAmount, String status) {
        this.orderId = orderId;
        this.customerId = customerId;
        this.idempotencyKey = idempotencyKey;
        this.totalAmount = totalAmount;
        this.status = status;
    }

    public String getOrderId() { return orderId; }
    public void setOrderId(String orderId) { this.orderId = orderId; }
    public String getCustomerId() { return customerId; }
    public void setCustomerId(String customerId) { this.customerId = customerId; }
    public String getIdempotencyKey() { return idempotencyKey; }
    public void setIdempotencyKey(String idempotencyKey) { this.idempotencyKey = idempotencyKey; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; this.updatedAt = Instant.now(); }
    public double getTotalAmount() { return totalAmount; }
    public void setTotalAmount(double totalAmount) { this.totalAmount = totalAmount; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
}
