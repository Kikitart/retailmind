package com.retailmind.server.dto.agent;

import java.time.LocalDateTime;

public record AgentWriteConfirmationResponse(
        Long id,
        Long taskId,
        String toolName,
        String idempotencyKey,
        String summary,
        String status,
        String resultBusinessType,
        Long resultBusinessId,
        LocalDateTime confirmedAt,
        LocalDateTime executedAt,
        LocalDateTime rejectedAt,
        LocalDateTime createdAt
) {
}
