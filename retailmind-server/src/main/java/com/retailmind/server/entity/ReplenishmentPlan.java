package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("replenishment_plan")
public class ReplenishmentPlan {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private String planNo;
    private Long storeId;
    private Long createdBy;
    private String sourceType;
    private Long sourceTaskId;
    private String status;
    private Integer totalItems;
    private Integer totalQuantity;
    private BigDecimal estimatedAmount;
    private String remark;
    private LocalDateTime submittedAt;
    private LocalDateTime completedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
