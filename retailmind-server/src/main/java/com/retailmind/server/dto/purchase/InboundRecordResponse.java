package com.retailmind.server.dto.purchase;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class InboundRecordResponse {
    private Long id;
    private String inboundNo;
    private Long purchaseOrderId;
    private String idempotencyKey;
    private Integer totalReceivedQuantity;
    private Long receivedBy;
    private String receivedByName;
    private String remark;
    private String detailJson;
    private LocalDateTime receivedAt;
    private LocalDateTime createdAt;
}
