package com.retailmind.server.dto.inventory;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record InventoryRiskDetailResponse(
        int analysisDays,
        LocalDate startDate,
        LocalDate endDate,
        InventoryRiskItemResponse item,
        int targetStockDays,
        BigDecimal expectedDemand,
        int quantityAfterMinimumOrder,
        String riskReason,
        String forecastCalculationDescription,
        List<String> calculationSteps
) {
}
