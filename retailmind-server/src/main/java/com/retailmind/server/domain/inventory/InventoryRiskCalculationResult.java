package com.retailmind.server.domain.inventory;

import com.retailmind.server.common.enums.InventoryRiskLevel;

import java.math.BigDecimal;

public record InventoryRiskCalculationResult(
        int availableQuantity,
        BigDecimal averageDailySales,
        BigDecimal sellableDays,
        int targetStockDays,
        BigDecimal expectedDemand,
        InventoryRiskLevel riskLevel,
        int rawReplenishmentQuantity,
        int quantityAfterMinimumOrder,
        int finalReplenishmentQuantity
) {
}
