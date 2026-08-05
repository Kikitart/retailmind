package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("decision_scheme_item")
public class DecisionSchemeItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long schemeId;
    private Long productId;
    private Long supplierId;
    private Integer priorityRank;
    private String riskType;
    private String severity;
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
    private String fulfillmentType;
    private String riskReason;
    private String priorityReason;
    private String allocationReason;
    private String calcSnapshot;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
