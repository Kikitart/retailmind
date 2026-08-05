package com.retailmind.server.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.entity.Notification;
import com.retailmind.server.event.BusinessEventMessage;
import com.retailmind.server.mapper.NotificationMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class NotificationServiceTest {

    @Mock
    private NotificationMapper notificationMapper;

    @Mock
    private SseNotificationService sseNotificationService;

    private NotificationService notificationService;

    @BeforeEach
    void setUp() {
        notificationService = new NotificationService(
                notificationMapper,
                sseNotificationService,
                new ObjectMapper().findAndRegisterModules()
        );
    }

    @Test
    void duplicateEventForSameUserShouldNotCreateNotificationOrPushSse() {
        when(notificationMapper.insertIgnore(any(Notification.class))).thenReturn(0);

        int created = notificationService.createFromEvent(message("event-001"));

        assertEquals(0, created);
        verify(sseNotificationService, never()).send(any(), any());
    }

    @Test
    void newEventShouldUseUserAndEventAsIdempotencyIdentity() {
        when(notificationMapper.insertIgnore(any(Notification.class))).thenReturn(1);
        Notification persisted = new Notification();
        persisted.setId(100L);
        persisted.setUserId(7L);
        persisted.setEventId("event-002");
        persisted.setReadFlag(false);
        persisted.setCreatedAt(LocalDateTime.now());
        when(notificationMapper.selectOne(any())).thenReturn(persisted);

        int created = notificationService.createFromEvent(message("event-002"));

        assertEquals(1, created);
        ArgumentCaptor<Notification> captor = ArgumentCaptor.forClass(Notification.class);
        verify(notificationMapper).insertIgnore(captor.capture());
        assertEquals(7L, captor.getValue().getUserId());
        assertEquals("event-002", captor.getValue().getEventId());
        verify(sseNotificationService).send(any(), any());
    }

    private BusinessEventMessage message(String eventId) {
        return new BusinessEventMessage(
                eventId,
                "plan.submitted",
                "REPLENISHMENT_PLAN",
                12L,
                List.of(7L),
                "待审批",
                "有新的补货计划",
                "WARNING",
                Map.of("planId", 12L),
                LocalDateTime.now()
        );
    }
}
