package com.retailmind.server.dto.sales;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SalesTrendResponse(
        Long storeId,
        String storeName,
        Long productId,
        String productName,
        int days,
        LocalDate startDate,
        LocalDate endDate,
        int totalQuantity,
        BigDecimal totalAmount,
        BigDecimal averageDailySales,
        List<SalesTrendPointResponse> points
) {
}
