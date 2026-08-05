package com.retailmind.server.dto.dashboard;

import java.math.BigDecimal;

public record DashboardMetricCards(
        long highRiskProductCount,
        long overstockProductCount,
        long pendingPlanCount,
        long inTransitPurchaseQuantity,
        BigDecimal inventoryTotalValue,
        BigDecimal monthPurchaseAmount
) {
}
