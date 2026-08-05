package com.retailmind.server.dto.purchase;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class PurchaseOrderListItemResponse {
    private Long id;
    private String purchaseNo;
    private Long replenishmentPlanId;
    private String replenishmentPlanNo;
    private Long storeId;
    private String storeName;
    private Long supplierId;
    private String supplierName;
    private String status;
    private String statusName;
    private Integer totalItems;
    private Integer totalQuantity;
    private Integer receivedQuantity;
    private Integer remainingQuantity;
    private BigDecimal totalAmount;
    private Long createdBy;
    private String createdByName;
    private Long planCreatedBy;
    private String supplierConfirmationNo;
    private String shipmentNo;
    private LocalDate expectedArrivalDate;
    private String remark;
    private LocalDateTime confirmedAt;
    private LocalDateTime shippedAt;
    private LocalDateTime receivedAt;
    private LocalDateTime cancelledAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
