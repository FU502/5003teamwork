package com.example._003.entity;

import jakarta.persistence.*;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "courier_task")
public class CourierTask {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "courier_id", nullable = false)
    private Long courierId;

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    // PICKUP_FROM_HOME：家→站点；DELIVER_TO_HOME：站点→家
    @Column(name = "task_type", nullable = false)
    private String taskType;

    @Column(name = "from_address")
    private String fromAddress;

    @Column(name = "to_address")
    private String toAddress;

    private String status;          // DISPATCHED / PICKED_UP / COMPLETED

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "finish_time")
    private LocalDateTime finishTime;
}