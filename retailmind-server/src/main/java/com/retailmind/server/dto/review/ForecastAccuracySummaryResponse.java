package com.retailmind.server.dto.review;

import java.math.BigDecimal;

public record ForecastAccuracySummaryResponse(
        long evaluatedCount,
        long totalForecastQuantity,
        long totalActualQuantity,
        BigDecimal mae,
        BigDecimal mape,
        long mapeSampleCount,
        long zeroActualExcludedCount
) {
}
