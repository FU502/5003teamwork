package com.example._003.entity;

import jakarta.persistence.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "dispatch_record")
public class DispatchRecord {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "rider_id", nullable = false)
    private Long riderId;

    // 🔥 新增：使用字符串记录这批运输的所有 orderId，用逗号分隔 (例如 "1,2,3")
    @Column(name = "orders", length = 1000)
    private String orders;

    @Column(name = "start_position")
    private Long startPosition;

    @Column(name = "end_position")
    private Long endPosition;

    private String status; // DISPATCHED, PICKED_UP, COMPLETED

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "finish_time")
    private LocalDateTime finishTime;
}