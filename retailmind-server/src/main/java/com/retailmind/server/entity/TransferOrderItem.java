package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("transfer_order_item")
public class TransferOrderItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long transferOrderId;
    private Long productId;
    private Integer requestedQuantity;
    private Integer approvedQuantity;
    private Integer shippedQuantity;
    private Integer receivedQuantity;
    private Integer packSize;
    private Integer sourceCurrentQuantitySnapshot;
    private Integer sourceReservedQuantitySnapshot;
    private Integer sourceProtectedQuantity;
    private Integer sourceTransferableQuantity;
    private Integer targetShortageQuantity;
    private String allocationReason;
    private String calcSnapshot;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
