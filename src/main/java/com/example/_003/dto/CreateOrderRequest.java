package com.example._003.dto;

import jakarta.persistence.*;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class CreateOrderRequest {
        @Column(name = "user_id", nullable = false)
        private Long userId;

        @Column(name = "business_type", nullable = false)
        private String businessType;
//    type = 0 正常运送， type = 1 跑腿

        @Column(name = "pickup_address", nullable = false)
        private String pickupAddress;

        @Column(name = "delivery_address", nullable = false)
        private String deliveryAddress;

        @Column(name = "item_desc")
        private String itemDesc;

        @Column(name = "weight_kg", precision = 8, scale = 2)
        private BigDecimal weightKg;
}
