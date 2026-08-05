package com.retailmind.server.dto.agent;

import java.time.LocalDateTime;

public record AgentToolResult<T>(
        Long taskId,
        Long callId,
        String toolName,
        boolean success,
        T data,
        Long durationMs,
        LocalDateTime executedAt
) {
}
