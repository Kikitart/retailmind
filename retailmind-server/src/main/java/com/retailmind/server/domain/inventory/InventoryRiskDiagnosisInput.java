package com.retailmind.server.domain.inventory;

import java.math.BigDecimal;

public record InventoryRiskDiagnosisInput(
        int availableQuantity,
        BigDecimal forecastDailyAverage,
        BigDecimal forecastDemand,
        BigDecimal sellableDays,
        int leadTimeDays,
        int safetyStockDays,
        int horizonDays
) {
}
