package com.retailmind.server.dto.agent;

import java.time.LocalDateTime;

public record StoreInventoryToolResponse(
        Long storeId,
        String storeCode,
        String storeName,
        Long productId,
        String productCode,
        String productName,
        int currentQuantity,
        int inTransitQuantity,
        int reservedQuantity,
        int availableQuantity,
        LocalDateTime updatedAt
) {
}
