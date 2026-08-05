package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("inbound_record")
public class InboundRecord {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String inboundNo;
    private Long purchaseOrderId;
    private String idempotencyKey;
    private Integer totalReceivedQuantity;
    private Long receivedBy;
    private String remark;
    private String detailJson;
    private LocalDateTime receivedAt;
    private LocalDateTime createdAt;
}
