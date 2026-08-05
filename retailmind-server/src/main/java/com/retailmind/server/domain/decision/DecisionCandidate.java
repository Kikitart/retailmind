package com.retailmind.server.domain.decision;

import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;

import java.math.BigDecimal;

public record DecisionCandidate(
        Long productId,
        InventoryRiskType riskType,
        InventoryRiskSeverity severity,
        BigDecimal sellableDays,
        BigDecimal forecastDailyAverage,
        int suggestedQuantity,
        int packSize,
        int minOrderQty,
        BigDecimal unitPurchasePrice
) {
}
