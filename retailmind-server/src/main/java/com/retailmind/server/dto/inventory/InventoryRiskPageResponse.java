package com.retailmind.server.dto.inventory;

import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.DemandForecastMethod;

import java.time.LocalDate;

public record InventoryRiskPageResponse(
        int analysisDays,
        LocalDate startDate,
        LocalDate endDate,
        LocalDate forecastDate,
        int forecastHorizonDays,
        DemandForecastMethod forecastMethod,
        String forecastMethodName,
        InventoryRiskSummaryResponse summary,
        PageResponse<InventoryRiskItemResponse> page
) {
}
