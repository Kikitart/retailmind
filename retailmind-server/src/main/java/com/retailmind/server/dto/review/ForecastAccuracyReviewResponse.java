package com.retailmind.server.dto.review;

import com.retailmind.server.common.api.PageResponse;

public record ForecastAccuracyReviewResponse(
        ForecastAccuracySummaryResponse summary,
        PageResponse<ForecastAccuracyRecordResponse> records
) {
}
