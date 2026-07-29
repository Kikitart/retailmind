package com.retailmind.server.dto.inventory;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class InventoryRiskSourceRow {

    private Long storeId;
    private String storeName;
    private Long productId;
    private String productCode;
    private String productName;
    private Long categoryId;
    private String categoryName;

    private Integer currentQuantity;
    private Integer inTransitQuantity;
    private Integer reservedQuantity;
    private BigDecimal averageDailySales;

    private Long supplierId;
    private String supplierName;
    private Integer leadTimeDays;
    private Integer safetyStockDays;
    private Integer packSize;
    private Integer minOrderQty;
    private BigDecimal purchasePrice;
}
