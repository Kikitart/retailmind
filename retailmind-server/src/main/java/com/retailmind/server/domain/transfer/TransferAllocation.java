package com.retailmind.server.domain.transfer;

import com.retailmind.server.common.enums.InventoryRiskType;

public record TransferAllocation(
        Long sourceStoreId,
        String sourceStoreName,
        String sourceCity,
        boolean sameCity,
        InventoryRiskType sourceRiskType,
        int currentQuantity,
        int reservedQuantity,
        int protectedQuantity,
        int transferableQuantity,
        int allocatedQuantity,
        int packSize,
        String allocationReason
) {
}
