package com.retailmind.server.domain.forecast;

import com.retailmind.server.common.enums.DemandForecastMethod;

import java.math.BigDecimal;

public record DemandForecastCalculationResult(
        DemandForecastMethod method,
        int horizonDays,
        int historyDays,
        int historyTotalQuantity,
        BigDecimal historyAverageDailySales,
        BigDecimal forecastDailyAverage,
        int forecastQuantity,
        boolean dataSufficient,
        String calculationDescription
) {
}
