package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("decision_scheme")
public class DecisionScheme {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String schemeNo;
    private Long storeId;
    private Long categoryId;
    private String riskType;
    private Boolean onlyHighRisk;
    private Integer forecastHorizonDays;
    private String forecastMethod;
    private BigDecimal budgetLimit;
    private Boolean preferTransfer;
    private String fulfillmentMode;
    private String status;
    private Integer totalCandidates;
    private Integer selectedItems;
    private Integer unmetItems;
    private Integer totalSuggestedQuantity;
    private Integer totalAllocatedQuantity;
    private BigDecimal suggestedAmount;
    private BigDecimal allocatedAmount;
    private BigDecimal remainingBudget;
    private Long createdBy;
    private Long convertedPlanId;
    private Integer convertedTransferOrderCount;
    private String remark;
    private String decisionNote;
    private String generationSnapshot;
    private LocalDateTime convertedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
