package com.retailmind.server.dto.purchase;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class PurchaseOrderItemResponse {
    private Long id;
    private Long replenishmentItemId;
    private Long productId;
    private String productCode;
    private String productName;
    private Integer orderedQuantity;
    private Integer shippedQuantity;
    private Integer receivedQuantity;
    private Integer remainingQuantity;
    private BigDecimal unitPurchasePrice;
    private BigDecimal lineAmount;
    private String sourceSnapshot;
}
