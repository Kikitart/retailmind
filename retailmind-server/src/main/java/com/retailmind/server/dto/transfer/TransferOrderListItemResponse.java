package com.retailmind.server.dto.transfer;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TransferOrderListItemResponse {
    private Long id;
    private String transferNo;
    private Long sourceStoreId;
    private String sourceStoreName;
    private Long targetStoreId;
    private String targetStoreName;
    private Long decisionSchemeId;
    private String decisionSchemeNo;
    private String status;
    private String statusName;
    private Integer totalItems;
    private Integer totalQuantity;
    private Long createdBy;
    private String createdByName;
    private Long approvedBy;
    private String approvedByName;
    private String approvalComment;
    private String remark;
    private LocalDateTime submittedAt;
    private LocalDateTime approvedAt;
    private LocalDateTime shippedAt;
    private LocalDateTime receivedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
