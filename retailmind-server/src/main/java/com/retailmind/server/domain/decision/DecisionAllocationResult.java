package com.retailmind.server.domain.decision;

import com.retailmind.server.common.enums.DecisionAllocationStatus;

import java.math.BigDecimal;

public record DecisionAllocationResult(
        DecisionCandidate candidate,
        int priorityRank,
        int allocatedQuantity,
        int unmetQuantity,
        BigDecimal suggestedAmount,
        BigDecimal allocatedAmount,
        DecisionAllocationStatus allocationStatus,
        String priorityReason,
        String allocationReason
) {
}
