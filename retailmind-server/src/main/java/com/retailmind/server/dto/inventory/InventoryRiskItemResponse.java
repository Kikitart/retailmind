package com.retailmind.server.dto.inventory;

import com.retailmind.server.common.enums.InventoryRiskLevel;
import lombok.Builder;
import lombok.Getter;

import java.math.BigDecimal;

@Getter
@Builder
public class InventoryRiskItemResponse {

    private Long storeId;
    private String storeName;
    private Long productId;
    private String productCode;
    private String productName;
    private Long categoryId;
    private String categoryName;

    private int currentQuantity;
    private int inTransitQuantity;
    private int reservedQuantity;
    private int availableQuantity;

    private BigDecimal averageDailySales;
    private BigDecimal sellableDays;

    private Long supplierId;
    private String supplierName;
    private int leadTimeDays;
    private int safetyStockDays;
    private int packSize;
    private int minOrderQty;
    private BigDecimal purchasePrice;

    private InventoryRiskLevel riskLevel;
    private String riskLevelName;
    private int rawReplenishmentQuantity;
    private int finalReplenishmentQuantity;
}
