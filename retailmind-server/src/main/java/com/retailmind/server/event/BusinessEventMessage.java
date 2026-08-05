package com.retailmind.server.event;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

public record BusinessEventMessage(
        String eventId,
        String eventType,
        String aggregateType,
        Long aggregateId,
        List<Long> recipientUserIds,
        String title,
        String content,
        String level,
        Map<String, Object> data,
        LocalDateTime occurredAt
) {
}
