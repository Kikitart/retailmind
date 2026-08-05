package com.retailmind.server.dto.dashboard;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class SupplierPerformanceItem {
    private Long supplierId;
    private String supplierName;
    private Long totalOrderCount;
    private Long completedOrderCount;
    private Long onTimeOrderCount;
    private BigDecimal onTimeRate;
    private BigDecimal averageDeliveryDays;
    private Long totalReceivedQuantity;
}
