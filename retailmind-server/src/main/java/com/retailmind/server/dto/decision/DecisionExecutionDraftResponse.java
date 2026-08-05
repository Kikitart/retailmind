package com.retailmind.server.dto.decision;

import com.retailmind.server.dto.replenishment.ReplenishmentPlanDetailResponse;
import com.retailmind.server.dto.transfer.TransferOrderDetailResponse;

import java.util.List;

public record DecisionExecutionDraftResponse(
        Long decisionSchemeId,
        String decisionSchemeNo,
        ReplenishmentPlanDetailResponse replenishmentPlan,
        List<TransferOrderDetailResponse> transferOrders,
        Integer purchaseItemCount,
        Integer transferOrderCount,
        Integer transferItemCount,
        String executionSummary
) {
}
