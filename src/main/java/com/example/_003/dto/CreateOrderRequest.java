package com.example._003.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CreateOrderRequest {
        private Long userId;

        private String businessType;        // 0 正常运送，1 跑腿

        // 真实地址
        private String pickupRealAddress;
        private BigDecimal pickupLongitude;
        private BigDecimal pickupLatitude;

        private String deliveryRealAddress;
        private BigDecimal deliveryLongitude;
        private BigDecimal deliveryLatitude;

        private String errandType;          // buy / send / collect
        private String pickupCode;          // 取件备注

        private String itemDesc;
        private BigDecimal weightKg;
}