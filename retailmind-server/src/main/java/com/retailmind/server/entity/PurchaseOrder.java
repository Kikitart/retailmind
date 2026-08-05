package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("purchase_order")
public class PurchaseOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String purchaseNo;
    private Long replenishmentPlanId;
    private Long storeId;
    private Long supplierId;
    private String status;
    private Integer totalItems;
    private Integer totalQuantity;
    private Integer receivedQuantity;
    private BigDecimal totalAmount;
    private Long createdBy;
    private Long confirmedBy;
    private String supplierConfirmationNo;
    private String shipmentNo;
    private LocalDate expectedArrivalDate;
    private String remark;
    private LocalDateTime confirmedAt;
    private LocalDateTime shippedAt;
    private LocalDateTime receivedAt;
    private Long cancelledBy;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
