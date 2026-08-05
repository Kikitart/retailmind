package com.retailmind.server.dto.notification;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class NotificationResponse {
    private Long id;
    private String eventId;
    private String eventType;
    private String title;
    private String content;
    private String level;
    private String businessType;
    private Long businessId;
    private String payloadJson;
    private Boolean readFlag;
    private LocalDateTime readAt;
    private LocalDateTime createdAt;
}
