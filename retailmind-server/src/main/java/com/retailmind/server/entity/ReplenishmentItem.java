package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("replenishment_item")
public class ReplenishmentItem {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long planId;
    private Long productId;
    private Long supplierId;
    private Integer suggestedQuantity;
    private Integer requestedQuantity;
    private Integer approvedQuantity;
    private BigDecimal unitPurchasePrice;
    private String reason;
    private String calcSnapshot;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
