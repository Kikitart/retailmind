package com.retailmind.server.dto.forecast;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record DemandForecastCalculateRequest(
        @NotNull(message = "门店ID不能为空")
        Long storeId,
        @NotNull(message = "商品ID不能为空")
        Long productId,
        LocalDate forecastDate,
        Integer horizonDays,
        String method
) {
}
