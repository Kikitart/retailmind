package com.retailmind.server.dto.agent;

import java.time.LocalDateTime;

public record AgentTaskEventResponse(
        Long taskId,
        String eventType,
        String status,
        String nodeName,
        String message,
        Object data,
        LocalDateTime occurredAt
) {
}
