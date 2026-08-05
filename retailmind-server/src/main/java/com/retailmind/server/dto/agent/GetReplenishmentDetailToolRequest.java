package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.NotNull;

public record GetReplenishmentDetailToolRequest(
        @NotNull(message = "Agent任务ID不能为空") Long taskId,
        @NotNull(message = "补货计划ID不能为空") Long planId
) {
}
