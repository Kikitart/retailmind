package com.retailmind.server.dto.agent;

import java.time.LocalDateTime;

public record AgentToolCallResponse(
        Long id,
        Long stepId,
        String toolName,
        String toolCategory,
        String status,
        String idempotencyKey,
        String requestJson,
        String responseJson,
        String errorCode,
        String errorMessage,
        Long durationMs,
        LocalDateTime startedAt,
        LocalDateTime finishedAt
) {
}
