package com.example._003.dto;

import lombok.Data;
import java.math.BigDecimal;

@Data
public class ErrandFeeResponse {
    private BigDecimal baseFee;
    private BigDecimal distanceFee;
    private BigDecimal extraFee;
    private BigDecimal totalFee;
    private String breakdown;
}
