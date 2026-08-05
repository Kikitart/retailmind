package com.retailmind.server.dto.forecast;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

public record ForecastEvaluationResponse(
        Long id,
        Long forecastId,
        LocalDate actualStartDate,
        LocalDate actualEndDate,
        int forecastQuantity,
        int actualQuantity,
        int absoluteError,
        BigDecimal percentageError,
        LocalDateTime evaluatedAt
) {
}
