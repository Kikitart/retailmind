package com.retailmind.server.dto.agent;

import com.retailmind.server.dto.inventory.InventoryRiskDetailResponse;

public record ReplenishmentCalculationToolResponse(
        Long storeId,
        Long productId,
        int suggestedQuantity,
        String conclusion,
        InventoryRiskDetailResponse calculationDetail
) {
}
