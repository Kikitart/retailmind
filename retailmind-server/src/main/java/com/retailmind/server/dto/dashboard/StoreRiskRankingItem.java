package com.retailmind.server.dto.dashboard;

import lombok.Data;

@Data
public class StoreRiskRankingItem {
    private Long storeId;
    private String storeName;
    private Long stockoutCount;
    private Long lowStockCount;
    private Long overstockCount;
    private Long noSalesCount;
    private Long totalRiskCount;
}
