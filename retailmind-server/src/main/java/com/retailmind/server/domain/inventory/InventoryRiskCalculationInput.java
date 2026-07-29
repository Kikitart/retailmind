package com.retailmind.server.domain.inventory;

import java.math.BigDecimal;

public record InventoryRiskCalculationInput(
        int currentQuantity,
        int inTransitQuantity,
        int reservedQuantity,
        BigDecimal averageDailySales,
        int leadTimeDays,
        int safetyStockDays,
        int packSize,
        int minOrderQty
) {
}
