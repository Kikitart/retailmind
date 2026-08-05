package com.retailmind.server.dto.forecast;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DemandForecastComparisonResponse(
        Long storeId,
        Long productId,
        LocalDate forecastDate,
        int horizonDays,
        DemandForecastResponse movingAverage,
        DemandForecastResponse weightedMovingAverage,
        int quantityDifference,
        BigDecimal differenceRate
) {
}
