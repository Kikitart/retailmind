package com.retailmind.server.dto.inventory;

public record InventoryRiskSummaryResponse(
        long total,
        long high,
        long medium,
        long low,
        long noSales,
        long stockout,
        long lowStock,
        long normal,
        long overstock
) {
}
