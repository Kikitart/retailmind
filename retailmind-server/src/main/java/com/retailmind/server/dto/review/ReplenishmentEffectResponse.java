package com.retailmind.server.dto.review;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ReplenishmentEffectResponse {
    private Long id;
    private Long replenishmentPlanId;
    private String replenishmentPlanNo;
    private Long replenishmentItemId;
    private Long decisionSchemeId;
    private String decisionSchemeNo;
    private Long decisionSchemeItemId;
    private Long storeId;
    private String storeName;
    private Long productId;
    private String productCode;
    private String productName;
    private String beforeRiskType;
    private String beforeSeverity;
    private String afterRiskType;
    private String afterSeverity;
    private Integer suggestedQuantity;
    private Integer requestedQuantity;
    private Integer approvedQuantity;
    private Integer transferPlannedQuantity;
    private Integer purchaseReceivedQuantity;
    private Integer transferReceivedQuantity;
    private Integer actualReceivedQuantity;
    private Integer expectedExecutionQuantity;
    private Integer quantityDeviation;
    private Integer requestDeviation;
    private Integer approvalDeviation;
    private Boolean stillShortage;
    private Boolean overstock;
    private String reviewStatus;
    private String reviewStatusName;
    private String reviewSnapshot;
    private LocalDateTime evaluatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
