package com.retailmind.server.dto.replenishment;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class ReplenishmentPlanListItemResponse {

    private Long id;
    private String planNo;

    private Long storeId;
    private String storeName;

    private Long createdBy;
    private String createdByName;

    private String sourceType;
    private String sourceTypeName;

    private String status;
    private String statusName;

    private Integer totalItems;
    private Integer totalQuantity;
    private BigDecimal estimatedAmount;

    private String remark;
    private LocalDateTime submittedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
