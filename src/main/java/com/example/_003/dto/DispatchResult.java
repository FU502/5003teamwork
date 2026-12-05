package com.example._003.dto;

import lombok.Data;

@Data
public class DispatchResult {
    private Long orderId;
    private Long riderId;
    private Integer businessType;
    private double distanceKm;
    private int activeOrderCount;
    private double score;
    private boolean success;
    private String message;
}
