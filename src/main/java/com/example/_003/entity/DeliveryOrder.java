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

//  '订单状态：PENDING待接单/PICKED_UP已取货/DELIVERED已送达/CANCELLED已取消',
    private String status;
//  未分配时为空
    @Column(name = "rider_id")
    private Long riderId;
    //  初始费用 = 所需站点数量*20
    @Column(name = "expected_fee", precision = 10, scale = 2)
    private BigDecimal expectedFee;

//  订单创建时间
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