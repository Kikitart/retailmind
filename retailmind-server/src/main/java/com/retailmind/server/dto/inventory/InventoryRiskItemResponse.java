package com.retailmind.server.dto.inventory;

import com.retailmind.server.common.enums.DemandForecastMethod;
import com.retailmind.server.common.enums.InventoryRiskLevel;
import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;
import com.retailmind.server.common.enums.SalesTrendDirection;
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

    private int salesLast7Days;
    private int salesPrevious7Days;
    private int salesLast14Days;
    private int salesLast30Days;
    private BigDecimal averageDailySales;
    private BigDecimal averageDailySales7Days;
    private BigDecimal averageDailySales14Days;
    private BigDecimal averageDailySales30Days;
    private BigDecimal weekOverWeekGrowthRate;
    private SalesTrendDirection salesTrend;
    private String salesTrendName;

    private DemandForecastMethod forecastMethod;
    private String forecastMethodName;
    private int forecastHorizonDays;
    private BigDecimal forecastDailyAverage;
    private int forecastDemand;
    private boolean forecastDataSufficient;
    private int expectedStockAtHorizon;

    private BigDecimal sellableDays;

    private Long supplierId;
    private String supplierName;
    private int leadTimeDays;
    private int safetyStockDays;
    private int packSize;
    private int minOrderQty;
    private BigDecimal purchasePrice;

    /** 旧版字段继续保留，避免已有前端和补货代码失效。 */
    private InventoryRiskLevel riskLevel;
    private String riskLevelName;

    private InventoryRiskType riskType;
    private String riskTypeName;
    private InventoryRiskSeverity severity;
    private String severityName;
    private int overstockThresholdDays;
    private String riskReason;
    private String suggestedAction;

    private int rawReplenishmentQuantity;
    private int finalReplenishmentQuantity;
}
