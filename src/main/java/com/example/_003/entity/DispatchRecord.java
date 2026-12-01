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

    @Column(name = "order_id", nullable = false)
    private Long orderId;

    @Column(name = "rider_id")
    private Long riderId;

    private String result;

    private String reason;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "finish_time")
    private LocalDateTime finishTime;

    private String route;

    @Column(name = "nf_route")
    private String nfRoute;

    @Column(name = "current_position")
    private Long currentPosition;

    @Column(name = "next_position")
    private Long nextPosition;
}
