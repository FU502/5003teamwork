package com.example._003.entity;

import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.*;
import lombok.Data;
import lombok.ToString;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@Entity
@Table(name = "courier")
public class Courier {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(unique = true, nullable = false)
    private String phone;

    private String name;
    @JsonIgnore
    @ToString.Exclude
    @Column(nullable = false, length = 100)
    private String password;

    private String status;          // free / BUSY

    @Column(precision = 3, scale = 2)
    private BigDecimal rating;

    // 服务范围：绑定到某个站点，负责该站点辐射区域的家↔站点
    @Column(name = "station_id", nullable = false)
    private Long stationId;

    // 当前坐标（用于就近派单）
    @Column(precision = 10, scale = 7)
    private BigDecimal currentLongitude;

    @Column(precision = 10, scale = 7)
    private BigDecimal currentLatitude;

    @Column(name = "created_at", updatable = false)
    private LocalDateTime createdAt;
}
