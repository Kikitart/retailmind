package com.retailmind.server.dto.transaction;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class InventoryTransactionResponse {
    private Long id;
    private String transactionNo;
    private Long storeId;
    private String storeName;
    private Long productId;
    private String productCode;
    private String productName;
    private String transactionType;
    private String transactionTypeName;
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
    private String operatorName;
    private String idempotencyKey;
    private String remark;
    private String snapshotJson;
    private LocalDateTime occurredAt;
    private LocalDateTime createdAt;
}
