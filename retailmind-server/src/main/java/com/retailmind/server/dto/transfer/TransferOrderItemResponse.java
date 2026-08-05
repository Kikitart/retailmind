package com.retailmind.server.dto.transfer;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TransferOrderItemResponse {
    private Long id;
    private Long productId;
    private String productCode;
    private String productName;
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
