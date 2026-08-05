package com.retailmind.server.domain.forecast;

import com.retailmind.server.common.enums.DemandForecastMethod;

import java.math.BigDecimal;

public record DemandForecastCalculationInput(
        int historyDays,
        int historyTotalQuantity,
        BigDecimal weightedQuantitySum,
        BigDecimal weightSum,
        int horizonDays,
        DemandForecastMethod method
) {
}
