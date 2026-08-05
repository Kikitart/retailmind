package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.NotNull;

import java.util.Map;

public record CompleteAgentTaskRequest(
        @NotNull(message = "Agent结果不能为空") Map<String, Object> result
) {
}
