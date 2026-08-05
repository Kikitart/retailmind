package com.retailmind.server.domain.transfer;

import java.util.List;

public record TransferSuggestionPlan(
        int requestedQuantity,
        int totalTransferableQuantity,
        int allocatedQuantity,
        int unmetQuantity,
        List<TransferAllocation> allocations
) {
}
