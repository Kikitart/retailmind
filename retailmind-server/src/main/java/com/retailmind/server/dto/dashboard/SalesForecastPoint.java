package com.retailmind.server.dto.dashboard;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class SalesForecastPoint {
    private LocalDate businessDate;
    private Integer actualSalesQuantity;
    private BigDecimal forecastDailyQuantity;
}
