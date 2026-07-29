package com.retailmind.server.dto.replenishment;

import java.util.List;

public record ReplenishmentPlanDetailResponse(
        ReplenishmentPlanListItemResponse plan,
        List<ReplenishmentItemResponse> items,
        List<ApprovalRecordResponse> approvalRecords
) {
}
