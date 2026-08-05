package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("replenishment_effect")
public class ReplenishmentEffect {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long replenishmentPlanId;
    private Long replenishmentItemId;
    private Long decisionSchemeId;
    private Long decisionSchemeItemId;
    private Long storeId;
    private Long productId;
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
    private String reviewSnapshot;
    private LocalDateTime evaluatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
