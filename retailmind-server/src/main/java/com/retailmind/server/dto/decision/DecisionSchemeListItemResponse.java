package com.retailmind.server.dto.decision;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class DecisionSchemeListItemResponse {

    private Long id;
    private String schemeNo;
    private Long storeId;
    private String storeName;
    private Long categoryId;
    private String categoryName;
    private String riskType;
    private String riskTypeName;
    private Boolean onlyHighRisk;
    private Integer forecastHorizonDays;
    private String forecastMethod;
    private String forecastMethodName;
    private BigDecimal budgetLimit;
    private Boolean preferTransfer;
    private String fulfillmentMode;
    private String fulfillmentModeName;
    private String status;
    private String statusName;
    private Integer totalCandidates;
    private Integer selectedItems;
    private Integer unmetItems;
    private Integer totalSuggestedQuantity;
    private Integer totalAllocatedQuantity;
    private BigDecimal suggestedAmount;
    private BigDecimal allocatedAmount;
    private BigDecimal remainingBudget;
    private Long createdBy;
    private String createdByName;
    private Long convertedPlanId;
    private String convertedPlanNo;
    private Integer convertedTransferOrderCount;
    private String remark;
    private String decisionNote;
    private String generationSnapshot;
    private LocalDateTime convertedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
