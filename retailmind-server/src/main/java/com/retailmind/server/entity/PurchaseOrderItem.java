package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("purchase_order_item")
public class PurchaseOrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long purchaseOrderId;
    private Long replenishmentItemId;
    private Long productId;
    private Integer orderedQuantity;
    private Integer shippedQuantity;
    private Integer receivedQuantity;
    private BigDecimal unitPurchasePrice;
    private BigDecimal lineAmount;
    private String sourceSnapshot;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
