package com.example._003.dto;

import lombok.Data;

@Data
public class ErrandFeeRequest {
    private String errandType;
    private double distanceKm;
    private boolean night;
}
