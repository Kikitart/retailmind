package com.retailmind.server.dto.transfer;

import java.util.List;

public record TransferSuggestionResponse(
        Long targetStoreId,
        String targetStoreName,
        Long productId,
        String productCode,
        String productName,
        Integer forecastHorizonDays,
        String forecastMethod,
        Integer requestedQuantity,
        Integer targetShortageQuantity,
        Integer totalTransferableQuantity,
        Integer allocatedQuantity,
        Integer unmetQuantity,
        Integer packSize,
        List<TransferSuggestionItemResponse> allocations,
        String ruleDescription
) {
}
