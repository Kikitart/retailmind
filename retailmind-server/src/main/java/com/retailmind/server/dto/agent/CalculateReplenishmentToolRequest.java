package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.NotNull;

public record CalculateReplenishmentToolRequest(
        @NotNull(message = "Agent任务ID不能为空") Long taskId,
        @NotNull(message = "门店ID不能为空") Long storeId,
        @NotNull(message = "商品ID不能为空") Long productId,
        Integer horizonDays,
        String forecastMethod
) {
}
