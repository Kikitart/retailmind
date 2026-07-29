package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("supplier_product")
public class SupplierProduct {

    @TableId
    private Long id;

    private Long supplierId;
    private Long productId;
    private Integer leadTimeDays;
    private Integer safetyStockDays;
    private Integer packSize;
    private Integer minOrderQty;
    private BigDecimal purchasePrice;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
