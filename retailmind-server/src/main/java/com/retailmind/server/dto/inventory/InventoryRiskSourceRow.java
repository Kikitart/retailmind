package com.retailmind.server.dto.inventory;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class InventoryRiskSourceRow {

    private Long storeId;
    private String storeName;
    private Long productId;
    private String productCode;
    private String productName;
    private Long categoryId;
    private String categoryName;
    private LocalDate launchDate;

    private Integer currentQuantity;
    private Integer inTransitQuantity;
    private Integer reservedQuantity;

    private Integer salesLast7Days;
    private Integer salesPrevious7Days;
    private Integer salesLast14Days;
    private Integer salesLast30Days;
    private BigDecimal weightedSales14Days;

    private Long supplierId;
    private String supplierName;
    private Integer leadTimeDays;
    private Integer safetyStockDays;
    private Integer packSize;
    private Integer minOrderQty;
    private BigDecimal purchasePrice;
}
