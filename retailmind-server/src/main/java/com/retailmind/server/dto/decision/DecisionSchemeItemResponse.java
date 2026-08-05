package com.retailmind.server.dto.decision;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class DecisionSchemeItemResponse {

    private Long id;
    private Long productId;
    private String productCode;
    private String productName;
    private Long supplierId;
    private String supplierName;
    private Integer priorityRank;
    private String riskType;
    private String riskTypeName;
    private String severity;
    private String severityName;
    private BigDecimal sellableDays;
    private BigDecimal forecastDailyAverage;
    private Integer forecastDemand;
    private Integer availableQuantity;
    private Integer suggestedQuantity;
    private Integer allocatedQuantity;
    private Integer transferQuantity;
    private Integer purchaseQuantity;
    private Integer sourceStoreCount;
    private Integer unmetQuantity;
    private Integer packSize;
    private Integer minOrderQty;
    private BigDecimal unitPurchasePrice;
    private BigDecimal suggestedAmount;
    private BigDecimal allocatedAmount;
    private String allocationStatus;
    private String allocationStatusName;
    private String fulfillmentType;
    private String fulfillmentTypeName;
    private String riskReason;
    private String priorityReason;
    private String allocationReason;
    private String calcSnapshot;
    private List<DecisionTransferAllocationResponse> transferAllocations;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
