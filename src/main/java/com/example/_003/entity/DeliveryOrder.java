package com.example._003.entity;

import jakarta.persistence.*;
import com.fasterxml.jackson.annotation.JsonIgnore;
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

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(name = "business_type", nullable = false)
    private String businessType;

    @Column(name = "errand_type", length = 16)
    private String errandType;

    @Column(name = "pickup_code")
    private String pickupCode;

    @JsonIgnore
    @Column(name = "verify_code", length = 4)
    private String verifyCode;
    // type = 0 正常运送， type = 1 跑腿

    // ===== 站点名（干线用，语义为「最近的站点名称」，系统计算得出） =====
    @Column(name = "pickup_address", nullable = false)
    private String pickupAddress;

    @Column(name = "delivery_address", nullable = false)
    private String deliveryAddress;

    // ===== 新增：真实门牌地址 + 坐标（末端配送用） =====
    @Column(name = "pickup_real_address")
    private String pickupRealAddress;

    @Column(name = "pickup_longitude", precision = 10, scale = 7)
    private BigDecimal pickupLongitude;

    @Column(name = "pickup_latitude", precision = 10, scale = 7)
    private BigDecimal pickupLatitude;

    @Column(name = "delivery_real_address")
    private String deliveryRealAddress;

    @Column(name = "delivery_longitude", precision = 10, scale = 7)
    private BigDecimal deliveryLongitude;

    @Column(name = "delivery_latitude", precision = 10, scale = 7)
    private BigDecimal deliveryLatitude;

    // ===== 新增：最近站点 ID（由坐标计算） =====
    @Column(name = "pickup_warehouse_id")
    private Long pickupWarehouseId;

    @Column(name = "delivery_warehouse_id")
    private Long deliveryWarehouseId;

    @Column(name = "item_desc")
    private String itemDesc;

    @Column(name = "weight_kg", precision = 8, scale = 2)
    private BigDecimal weightKg;

    // 订单状态：
    // WAITING_PICKUP_COURIER 待取件
    // PICKING_UP 取件中
    // AT_PICKUP_STATION 已到起始站点（中间态，可跳过）
    // PENDING 待干线接单
    // ACCEPTED 干线运输中
    // WAITING_DELIVERY_COURIER 待送货到家
    // DELIVERING 送货中
    // DELIVERED 已送达
    // CANCELLED 已取消
    @Column(length = 32, nullable = false)
    private String status;

    @Column(name = "rider_id")
    private Long riderId;

    @Column(name = "expected_fee", precision = 10, scale = 2)
    private BigDecimal expectedFee;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at")
    private LocalDateTime updatedAt;

    @Column(length = 1000)
    private String route;

    @Column(name = "nf_route", length = 1000)
    private String nfRoute;

    @Column(name = "current_position")
    private Long currentPosition;

    @Column(name = "next_position")
    private Long nextPosition;
}
