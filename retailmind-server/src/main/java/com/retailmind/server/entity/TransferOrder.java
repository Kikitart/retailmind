package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("transfer_order")
public class TransferOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String transferNo;
    private Long sourceStoreId;
    private Long targetStoreId;
    private Long decisionSchemeId;
    private String status;
    private Integer totalItems;
    private Integer totalQuantity;
    private Long createdBy;
    private Long approvedBy;
    private String approvalComment;
    private String remark;
    private String requestSnapshot;
    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime shippedAt;
    private LocalDateTime receivedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
