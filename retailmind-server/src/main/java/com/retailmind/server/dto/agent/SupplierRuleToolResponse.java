package com.retailmind.server.dto.agent;

import java.math.BigDecimal;

public record SupplierRuleToolResponse(
        Long supplierId,
        String supplierCode,
        String supplierName,
        Long productId,
        String productCode,
        String productName,
        int leadTimeDays,
        int safetyStockDays,
        int packSize,
        int minOrderQty,
        BigDecimal purchasePrice
) {
}
