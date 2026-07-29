package com.retailmind.server.dto.inventory;

import com.retailmind.server.common.api.PageResponse;

import java.time.LocalDate;

public record InventoryRiskPageResponse(
        int analysisDays,
        LocalDate startDate,
        LocalDate endDate,
        InventoryRiskSummaryResponse summary,
        PageResponse<InventoryRiskItemResponse> page
) {
}
