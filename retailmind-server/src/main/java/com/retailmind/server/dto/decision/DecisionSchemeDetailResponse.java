package com.retailmind.server.dto.decision;

import java.util.List;

public record DecisionSchemeDetailResponse(
        DecisionSchemeListItemResponse scheme,
        List<DecisionSchemeItemResponse> items,
        List<DecisionSchemeItemResponse> unmetItems,
        List<String> budgetAllocationRules
) {
}
