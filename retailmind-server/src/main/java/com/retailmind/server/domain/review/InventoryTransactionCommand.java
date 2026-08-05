package com.retailmind.server.domain.review;

import com.retailmind.server.common.enums.InventoryTransactionType;

import java.time.LocalDateTime;

public record InventoryTransactionCommand(
        Long storeId,
        Long productId,
        InventoryTransactionType transactionType,
        int beforeQuantity,
        int changeQuantity,
        int afterQuantity,
        int beforeInTransitQuantity,
        int inTransitChangeQuantity,
        int afterInTransitQuantity,
        int beforeReservedQuantity,
        int reservedChangeQuantity,
        int afterReservedQuantity,
        String businessType,
        Long businessId,
        Long operatorId,
        String idempotencyKey,
        String remark,
        Object snapshot,
        LocalDateTime occurredAt
) {
}
