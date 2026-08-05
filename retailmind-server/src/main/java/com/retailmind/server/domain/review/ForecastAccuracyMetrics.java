package com.retailmind.server.domain.review;

import java.math.BigDecimal;

public record ForecastAccuracyMetrics(
        int evaluatedCount,
        BigDecimal mae,
        BigDecimal mape,
        int mapeSampleCount,
        int zeroActualExcludedCount
) {
}
