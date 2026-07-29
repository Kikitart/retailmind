package com.retailmind.server.dto.replenishment;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class ReplenishmentItemResponse {

    private Long id;

    private Long productId;
    private String productCode;
    private String productName;

    private Long supplierId;
    private String supplierName;

    private Integer suggestedQuantity;
    private Integer requestedQuantity;
    private Integer approvedQuantity;

    private BigDecimal unitPurchasePrice;
    private BigDecimal lineAmount;

    private String reason;
    private String calcSnapshot;
}
