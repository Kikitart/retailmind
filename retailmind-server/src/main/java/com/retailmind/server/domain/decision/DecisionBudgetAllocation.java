package com.retailmind.server.domain.decision;

import java.math.BigDecimal;
import java.util.List;

public record DecisionBudgetAllocation(
        List<DecisionAllocationResult> results,
        BigDecimal suggestedAmount,
        BigDecimal allocatedAmount,
        BigDecimal remainingBudget
) {
}
