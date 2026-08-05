package com.retailmind.server.dto.sales;

import com.retailmind.server.common.enums.SalesTrendDirection;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record SalesStatisticsResponse(
        Long storeId,
        String storeName,
        Long productId,
        String productCode,
        String productName,
        LocalDate statisticsDate,
        int salesLast7Days,
        int salesPrevious7Days,
        int salesLast14Days,
        int salesLast30Days,
        BigDecimal averageDailySales7Days,
        BigDecimal averageDailySales14Days,
        BigDecimal averageDailySales30Days,
        BigDecimal weekOverWeekGrowthRate,
        SalesTrendDirection trendDirection,
        String trendDirectionName,
        List<WeekdaySalesPatternResponse> weekdayPattern,
        List<SalesTrendPointResponse> recent30DayTrend
) {
}
