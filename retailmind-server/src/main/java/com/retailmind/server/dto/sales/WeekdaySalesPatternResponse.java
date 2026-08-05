package com.retailmind.server.dto.sales;

import java.math.BigDecimal;

public record WeekdaySalesPatternResponse(
        int dayOfWeek,
        String dayName,
        BigDecimal averageQuantity
) {
}
