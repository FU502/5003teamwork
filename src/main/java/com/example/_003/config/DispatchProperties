package com.example._003.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

@Data
@Component
@ConfigurationProperties(prefix = "dispatch")
public class DispatchProperties {

    private double errandRadiusKm = 10.0;
    private double logisticsRadiusKm = 50.0;
    private int maxActiveOrders = 5;

    private BigDecimal errandBaseFee = new BigDecimal("8.00");
    private double errandBaseKm = 3.0;
    private BigDecimal errandMidPricePerKm = new BigDecimal("1.50");
    private BigDecimal errandLongPricePerKm = new BigDecimal("2.50");
    private BigDecimal errandBuyExtra = new BigDecimal("3.00");
    private BigDecimal nightExtraRate = new BigDecimal("0.20");
}
