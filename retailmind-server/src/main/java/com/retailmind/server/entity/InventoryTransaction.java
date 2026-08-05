package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("inventory_transaction")
public class InventoryTransaction {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String transactionNo;
    private Long storeId;
    private Long productId;
    private String transactionType;
    private Integer beforeQuantity;
    private Integer changeQuantity;
    private Integer afterQuantity;
    private Integer beforeInTransitQuantity;
    private Integer inTransitChangeQuantity;
    private Integer afterInTransitQuantity;
    private Integer beforeReservedQuantity;
    private Integer reservedChangeQuantity;
    private Integer afterReservedQuantity;
    private String businessType;
    private Long businessId;
    private Long operatorId;
    private String idempotencyKey;
    private String remark;
    private String snapshotJson;
    private LocalDateTime occurredAt;
    private LocalDateTime createdAt;
}
