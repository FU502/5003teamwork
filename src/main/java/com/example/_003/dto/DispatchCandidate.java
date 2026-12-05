package com.example._003.dto;

import lombok.AllArgsConstructor;
import lombok.Data;

@Data
@AllArgsConstructor
public class DispatchCandidate {
    private Long riderId;
    private double distanceKm;
    private int activeOrderCount;
    private double score;
}
