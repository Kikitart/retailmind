package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.NotificationLevel;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.dto.notification.NotificationQuery;
import com.retailmind.server.dto.notification.NotificationResponse;
import com.retailmind.server.dto.notification.ReadAllResponse;
import com.retailmind.server.dto.notification.UnreadCountResponse;
import com.retailmind.server.entity.Notification;
import com.retailmind.server.event.BusinessEventMessage;
import com.retailmind.server.mapper.NotificationMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Locale;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class NotificationService {

    private final NotificationMapper notificationMapper;
    private final SseNotificationService sseNotificationService;
    private final ObjectMapper objectMapper;

    public PageResponse<NotificationResponse> query(
            NotificationQuery query,
            Long userId
    ) {
        Page<NotificationResponse> page = new Page<>(query.getPage(), query.getSize());
        IPage<NotificationResponse> result = notificationMapper.selectNotificationPage(
                page,
                userId,
                query.getUnreadOnly(),
                normalizeText(query.getEventType()),
                normalizeOptionalLevel(query.getLevel())
        );
        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    public UnreadCountResponse unreadCount(Long userId) {
        return new UnreadCountResponse(notificationMapper.countUnread(userId));
    }

    @Transactional
    public NotificationResponse markRead(Long notificationId, Long userId) {
        Notification notification = requireOwned(notificationId, userId);
        if (!Boolean.TRUE.equals(notification.getReadFlag())) {
            notificationMapper.markRead(notificationId, userId, LocalDateTime.now());
        }
        return toResponse(requireOwned(notificationId, userId));
    }

    @Transactional
    public ReadAllResponse markAllRead(Long userId) {
        return new ReadAllResponse(
                notificationMapper.markAllRead(userId, LocalDateTime.now())
        );
    }

    @Transactional
    public int createFromEvent(BusinessEventMessage message) {
        if (message == null || !StringUtils.hasText(message.eventId())) {
            throw new IllegalArgumentException("业务事件缺少eventId");
        }
        Set<Long> recipients = new LinkedHashSet<>(
                message.recipientUserIds() == null ? Set.of() : message.recipientUserIds()
        );
        recipients.remove(null);
        if (recipients.isEmpty()) {
            return 0;
        }

        String payloadJson = writeJson(message);
        int created = 0;
        for (Long userId : recipients) {
            Notification notification = new Notification();
            notification.setUserId(userId);
            notification.setEventId(message.eventId());
            notification.setEventType(message.eventType());
            notification.setTitle(message.title());
            notification.setContent(message.content());
            notification.setLevel(normalizeLevel(message.level()));
            notification.setBusinessType(message.aggregateType());
            notification.setBusinessId(message.aggregateId());
            notification.setPayloadJson(payloadJson);
            notification.setReadFlag(false);
            notification.setCreatedAt(
                    message.occurredAt() == null ? LocalDateTime.now() : message.occurredAt()
            );
            int affected = notificationMapper.insertIgnore(notification);
            if (affected == 1) {
                created++;
                Notification persisted = notificationMapper.selectOne(
                        new LambdaQueryWrapper<Notification>()
                                .eq(Notification::getUserId, userId)
                                .eq(Notification::getEventId, message.eventId())
                                .last("LIMIT 1")
                );
                if (persisted != null) {
                    sseNotificationService.send(userId, toResponse(persisted));
                }
            }
        }
        return created;
    }

    private Notification requireOwned(Long notificationId, Long userId) {
        Notification notification = notificationMapper.selectOne(
                new LambdaQueryWrapper<Notification>()
                        .eq(Notification::getId, notificationId)
                        .eq(Notification::getUserId, userId)
                        .last("LIMIT 1")
        );
        if (notification == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "消息不存在");
        }
        return notification;
    }

    private NotificationResponse toResponse(Notification notification) {
        NotificationResponse response = new NotificationResponse();
        response.setId(notification.getId());
        response.setEventId(notification.getEventId());
        response.setEventType(notification.getEventType());
        response.setTitle(notification.getTitle());
        response.setContent(notification.getContent());
        response.setLevel(notification.getLevel());
        response.setBusinessType(notification.getBusinessType());
        response.setBusinessId(notification.getBusinessId());
        response.setPayloadJson(notification.getPayloadJson());
        response.setReadFlag(notification.getReadFlag());
        response.setReadAt(notification.getReadAt());
        response.setCreatedAt(notification.getCreatedAt());
        return response;
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String normalizeLevel(String value) {
        String normalized = normalizeOptionalLevel(value);
        return normalized == null ? NotificationLevel.INFO.name() : normalized;
    }

    private String normalizeOptionalLevel(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return NotificationLevel.valueOf(value.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "消息级别仅支持INFO/WARNING/SUCCESS/ERROR");
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("消息事件序列化失败", exception);
        }
    }
}
