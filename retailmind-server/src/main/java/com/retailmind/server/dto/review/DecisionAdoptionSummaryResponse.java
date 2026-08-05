package com.retailmind.server.dto.review;

import java.math.BigDecimal;

public record DecisionAdoptionSummaryResponse(
        int schemeCount,
        int convertedSchemeCount,
        int suggestedItemCount,
        int adoptedItemCount,
        BigDecimal itemAdoptionRate,
        int suggestedQuantity,
        int adoptedQuantity,
        BigDecimal quantityAdoptionRate,
        int transferPlannedQuantity,
        int purchasePlannedQuantity,
        int transferReceivedQuantity,
        int purchaseReceivedQuantity,
        BigDecimal executionCompletionRate
) {
}
