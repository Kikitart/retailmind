package com.retailmind.server.dto.agent;

import java.time.LocalDateTime;

public record AgentStepResponse(
        Long id,
        Integer stepNo,
        String nodeName,
        String stepType,
        String status,
        String requestJson,
        String responseJson,
        String errorCode,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt
) {
}
