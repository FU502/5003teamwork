package com.example._003.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "delivery_order")
public class DeliveryOrder {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "order_no", unique = true, nullable = false)
    private String orderNo;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "business_type", nullable = false)
    private String businessType;

    @Column(name = "pickup_address", nullable = false)
    private String pickupAddress;

    @Column(name = "delivery_address", nullable = false)
    private String deliveryAddress;

    @Column(name = "item_desc")
    private String itemDesc;

    @Column(name = "weight_kg", precision = 8, scale = 2)
    private BigDecimal weightKg;

    private String status;

    @Column(name = "rider_id")
    private Long riderId;

    @Column(name = "dispatch_status")
    private String dispatchStatus;

    @Column(name = "expected_fee", precision = 10, scale = 2)
    private BigDecimal expectedFee;

    @Column(name = "matched_at")
    private LocalDateTime matchedAt;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;
}