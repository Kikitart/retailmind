package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("inventory_risk_snapshot")
public class InventoryRiskSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;

    private LocalDate snapshotDate;
    private Long storeId;
    private Long productId;
    private String riskType;
    private String severity;
    private Integer availableQuantity;
    private Integer forecastDemand;
    private Integer expectedStockAtHorizon;
    private Integer suggestedQuantity;
    private String riskReason;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
