package com.retailmind.server.dto.review;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class DecisionAdoptionItemResponse {
    private Long schemeId;
    private String schemeNo;
    private Long storeId;
    private String storeName;
    private Long createdBy;
    private String createdByName;
    private String status;
    private Integer suggestedItemCount;
    private Integer adoptedItemCount;
    private BigDecimal itemAdoptionRate;
    private Integer suggestedQuantity;
    private Integer adoptedQuantity;
    private BigDecimal quantityAdoptionRate;
    private Integer transferPlannedQuantity;
    private Integer purchasePlannedQuantity;
    private Integer transferReceivedQuantity;
    private Integer purchaseReceivedQuantity;
    private Integer actualFulfilledQuantity;
    private BigDecimal executionCompletionRate;
    private Long convertedPlanId;
    private Integer convertedTransferOrderCount;
    private LocalDateTime createdAt;
    private LocalDateTime convertedAt;
}
