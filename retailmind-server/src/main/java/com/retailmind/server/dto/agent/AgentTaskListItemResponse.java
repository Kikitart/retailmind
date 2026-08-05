package com.retailmind.server.dto.agent;

import java.time.LocalDateTime;

public record AgentTaskListItemResponse(
        Long id,
        String taskNo,
        String threadId,
        Long userId,
        String username,
        String realName,
        String question,
        String intent,
        String status,
        String statusName,
        Integer maxToolCalls,
        Integer toolCallCount,
        String errorCode,
        String errorMessage,
        LocalDateTime startedAt,
        LocalDateTime finishedAt,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
}
