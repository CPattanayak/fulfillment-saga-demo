package com.example.fulfillment.inventory.activities;

import com.example.fulfillment.common.activities.InventoryActivities;
import com.example.fulfillment.common.dto.Address;
import com.example.fulfillment.common.dto.OrderItem;
import com.example.fulfillment.common.dto.WarehouseAllocation;
import com.example.fulfillment.inventory.entity.ReservationEntity;
import com.example.fulfillment.inventory.entity.WarehouseEntity;
import com.example.fulfillment.inventory.entity.WarehouseStockEntity;
import com.example.fulfillment.inventory.repository.ReservationRepository;
import com.example.fulfillment.inventory.repository.WarehouseRepository;
import com.example.fulfillment.inventory.repository.WarehouseStockRepository;
import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import io.temporal.failure.ApplicationFailure;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.util.*;

@Component
public class InventoryActivitiesImpl implements InventoryActivities {

    private final WarehouseRepository warehouseRepository;
    private final WarehouseStockRepository stockRepository;
    private final ReservationRepository reservationRepository;
    private final RedisTemplate<String, String> redisTemplate;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @Value("${inventory.reservationTtlMinutes:15}")
    private long reservationTtlMinutes;

    public InventoryActivitiesImpl(WarehouseRepository warehouseRepository,
                                    WarehouseStockRepository stockRepository,
                                    ReservationRepository reservationRepository,
                                    RedisTemplate<String, String> redisTemplate) {
        this.warehouseRepository = warehouseRepository;
        this.stockRepository = stockRepository;
        this.reservationRepository = reservationRepository;
        this.redisTemplate = redisTemplate;
    }

    @Override
    public List<WarehouseAllocation> allocateWarehouses(String orderId, List<OrderItem> items, Address shippingAddress) {
        List<WarehouseEntity> warehouses = warehouseRepository.findAll();
        warehouses.sort(Comparator.comparingDouble(w -> haversineKm(
            shippingAddress.getLatitude(), shippingAddress.getLongitude(), w.getLatitude(), w.getLongitude())));

        // Remaining quantity needed per SKU, mutated as warehouses are consumed nearest-first.
        Map<String, Integer> remaining = new LinkedHashMap<>();
        Map<String, Double> unitPrices = new HashMap<>();
        for (OrderItem item : items) {
            remaining.put(item.getSku(), item.getQuantity());
            unitPrices.put(item.getSku(), item.getUnitPrice());
        }

        Map<String, List<OrderItem>> byWarehouse = new LinkedHashMap<>();

        for (WarehouseEntity warehouse : warehouses) {
            if (remaining.values().stream().allMatch(q -> q <= 0)) break;

            for (Map.Entry<String, Integer> entry : remaining.entrySet()) {
                String sku = entry.getKey();
                int need = entry.getValue();
                if (need <= 0) continue;

                Optional<WarehouseStockEntity> stockOpt =
                    stockRepository.findByWarehouseIdAndSku(warehouse.getWarehouseId(), sku);
                if (stockOpt.isEmpty()) continue;

                int take = Math.min(need, stockOpt.get().getAvailableQty());
                if (take <= 0) continue;

                byWarehouse
                    .computeIfAbsent(warehouse.getWarehouseId(), k -> new ArrayList<>())
                    .add(new OrderItem(sku, take, unitPrices.get(sku)));
                remaining.put(sku, need - take);
            }
        }

        boolean fullyAllocated = remaining.values().stream().allMatch(q -> q <= 0);
        if (!fullyAllocated) {
            throw ApplicationFailure.newNonRetryableFailure(
                "Insufficient stock across all warehouses for order " + orderId, "OutOfStock");
        }

        List<WarehouseAllocation> allocations = new ArrayList<>();
        for (Map.Entry<String, List<OrderItem>> entry : byWarehouse.entrySet()) {
            allocations.add(new WarehouseAllocation(entry.getKey(), entry.getValue()));
        }
        return allocations; // >1 entries here is exactly what triggers a split shipment.
    }

    @Override
    @Transactional
    public String reserveInventory(String orderId, WarehouseAllocation allocation) {
        List<OrderItem> decremented = new ArrayList<>();
        try {
            for (OrderItem item : allocation.getItems()) {
                int updated = stockRepository.decrementAvailable(
                    allocation.getWarehouseId(), item.getSku(), item.getQuantity());
                if (updated == 0) {
                    // Someone else took the stock between allocation and reservation -- roll back
                    // what we already decremented in this loop and fail fast (retryable: the
                    // workflow's activity retry will re-run allocation from a fresher read).
                    throw new IllegalStateException("Stock changed concurrently for sku " + item.getSku());
                }
                decremented.add(item);
            }
        } catch (IllegalStateException e) {
            for (OrderItem item : decremented) {
                stockRepository.restoreAvailable(allocation.getWarehouseId(), item.getSku(), item.getQuantity());
            }
            throw e; // retryable -- InventoryActivities' default RetryOptions will re-attempt
        }

        String reservationId = UUID.randomUUID().toString();
        Instant expiresAt = Instant.now().plus(Duration.ofMinutes(reservationTtlMinutes));

        ReservationEntity reservation = new ReservationEntity();
        reservation.setReservationId(reservationId);
        reservation.setOrderId(orderId);
        reservation.setWarehouseId(allocation.getWarehouseId());
        reservation.setStatus("RESERVED");
        reservation.setExpiresAt(expiresAt);
        try {
            reservation.setItemsJson(objectMapper.writeValueAsString(allocation.getItems()));
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
        reservationRepository.save(reservation);

        // Cache-backed TTL trigger (Redis here; swap for Infinispan/Ignite by implementing the
        // same set/delete calls against those clients). The VALUE is disposable -- only the KEY
        // firing an expiry event matters, since ReservationExpiryListener re-reads the
        // authoritative row from Postgres by reservationId.
        redisTemplate.opsForValue().set(
            "reservation:" + reservationId, orderId, Duration.ofMinutes(reservationTtlMinutes));

        return reservationId;
    }

    @Override
    public void confirmReservation(String reservationId) {
        redisTemplate.delete("reservation:" + reservationId);
        reservationRepository.findById(reservationId).ifPresent(r -> {
            r.setStatus("CONFIRMED");
            reservationRepository.save(r);
        });
    }

    @Override
    @Transactional
    public void releaseInventory(String reservationId) {
        Optional<ReservationEntity> reservationOpt = reservationRepository.findById(reservationId);
        if (reservationOpt.isEmpty()) return; // already released/confirmed, or never existed

        ReservationEntity reservation = reservationOpt.get();
        if (!"RESERVED".equals(reservation.getStatus())) return; // idempotent

        try {
            List<OrderItem> items = objectMapper.readValue(
                reservation.getItemsJson(), new TypeReference<List<OrderItem>>() {});
            for (OrderItem item : items) {
                stockRepository.restoreAvailable(reservation.getWarehouseId(), item.getSku(), item.getQuantity());
            }
        } catch (Exception e) {
            throw new RuntimeException(e);
        }

        reservation.setStatus("RELEASED");
        reservationRepository.save(reservation);
        redisTemplate.delete("reservation:" + reservationId);
    }

    private double haversineKm(double lat1, double lon1, double lat2, double lon2) {
        double r = 6371;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLon = Math.toRadians(lon2 - lon1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
            + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
            * Math.sin(dLon / 2) * Math.sin(dLon / 2);
        double c = 2 * Math.atan2(Math.sqrt(a), Math.sqrt(1 - a));
        return r * c;
    }
}
