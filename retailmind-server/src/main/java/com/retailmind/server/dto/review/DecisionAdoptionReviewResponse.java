package com.retailmind.server.dto.review;

import java.util.List;

public record DecisionAdoptionReviewResponse(
        DecisionAdoptionSummaryResponse summary,
        List<DecisionAdoptionItemResponse> schemes
) {
}
