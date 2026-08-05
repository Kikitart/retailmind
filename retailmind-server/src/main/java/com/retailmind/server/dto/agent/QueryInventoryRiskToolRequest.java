package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record QueryInventoryRiskToolRequest(
        @NotNull(message = "Agent任务ID不能为空") Long taskId,
        Long storeId,
        Long categoryId,
        String keyword,
        String riskType,
        String severity,
        Integer horizonDays,
        String forecastMethod,
        @Min(value = 1, message = "页码不能小于1") Integer page,
        @Min(value = 1, message = "每页数量不能小于1")
        @Max(value = 100, message = "每页数量不能超过100") Integer size
) {
}
