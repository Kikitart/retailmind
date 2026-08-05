package com.retailmind.server.dto.forecast;

import com.retailmind.server.common.enums.DemandForecastMethod;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record DemandForecastResponse(
        Long id,
        Long storeId,
        String storeName,
        Long productId,
        String productCode,
        String productName,
        LocalDate forecastDate,
        LocalDate forecastEndDate,
        int horizonDays,
        DemandForecastMethod method,
        String methodName,
        LocalDate historyStartDate,
        LocalDate historyEndDate,
        int historyDays,
        int historyTotalQuantity,
        BigDecimal historyAverageDailySales,
        BigDecimal forecastDailyAverage,
        int forecastQuantity,
        boolean dataSufficient,
        String calculationDescription,
        boolean persisted,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
