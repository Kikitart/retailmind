package com.retailmind.server.dto.review;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ForecastAccuracyAggregateRow {
    private Long evaluatedCount;
    private Long totalForecastQuantity;
    private Long totalActualQuantity;
    private BigDecimal mae;
    private BigDecimal mape;
    private Long mapeSampleCount;
    private Long zeroActualExcludedCount;
}
