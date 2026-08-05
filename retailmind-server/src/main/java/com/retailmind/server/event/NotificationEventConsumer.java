package com.retailmind.server.event;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.domain.notification.NotificationRetryPolicy;
import com.retailmind.server.entity.BusinessEventFailureLog;
import com.retailmind.server.mapper.BusinessEventFailureLogMapper;
import com.retailmind.server.service.NotificationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.annotation.RabbitListener;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.messaging.handler.annotation.Header;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

import static com.retailmind.server.config.RetailMindRabbitConfig.BUSINESS_EXCHANGE;
import static com.retailmind.server.config.RetailMindRabbitConfig.DEAD_LETTER_EXCHANGE;
import static com.retailmind.server.config.RetailMindRabbitConfig.NOTIFICATION_FAILED_ROUTING_KEY;
import static com.retailmind.server.config.RetailMindRabbitConfig.NOTIFICATION_QUEUE;

@Slf4j
@Component
@RequiredArgsConstructor
public class NotificationEventConsumer {

    public static final String RETRY_HEADER = "x-retailmind-retry-count";

    private final NotificationService notificationService;
    private final NotificationRetryPolicy retryPolicy;
    private final RabbitTemplate rabbitTemplate;
    private final BusinessEventFailureLogMapper businessEventFailureLogMapper;
    private final ObjectMapper objectMapper;

    @RabbitListener(queues = NOTIFICATION_QUEUE)
    public void consume(
            BusinessEventMessage message,
            @Header(name = RETRY_HEADER, required = false) Integer retryCount
    ) {
        try {
            notificationService.createFromEvent(message);
        } catch (Exception exception) {
            int current = retryCount == null ? 0 : retryCount;
            if (retryPolicy.shouldRetry(current)) {
                int next = retryPolicy.nextRetryCount(current);
                log.warn("Notification event consume failed, retrying: eventId={}, retry={}",
                        message == null ? null : message.eventId(), next, exception);
                rabbitTemplate.convertAndSend(
                        BUSINESS_EXCHANGE,
                        message.eventType(),
                        message,
                        rabbitMessage -> {
                            rabbitMessage.getMessageProperties().setHeader(RETRY_HEADER, next);
                            return rabbitMessage;
                        }
                );
                return;
            }
            log.error("Notification event moved to DLQ: eventId={}",
                    message == null ? null : message.eventId(), exception);
            saveFailureLog(message, current, exception);
            rabbitTemplate.convertAndSend(
                    DEAD_LETTER_EXCHANGE,
                    NOTIFICATION_FAILED_ROUTING_KEY,
                    message,
                    rabbitMessage -> {
                        rabbitMessage.getMessageProperties().setHeader(RETRY_HEADER, current);
                        rabbitMessage.getMessageProperties().setHeader(
                                "x-retailmind-failure-message",
                                truncate(exception.getMessage(), 500)
                        );
                        return rabbitMessage;
                    }
            );
        }
    }

    private void saveFailureLog(
            BusinessEventMessage message,
            int retryCount,
            Exception exception
    ) {
        if (message == null || message.eventId() == null) {
            return;
        }
        try {
            LocalDateTime now = LocalDateTime.now();
            BusinessEventFailureLog failureLog = new BusinessEventFailureLog();
            failureLog.setEventId(message.eventId());
            failureLog.setEventType(message.eventType());
            failureLog.setQueueName(NOTIFICATION_QUEUE);
            failureLog.setRetryCount(retryCount);
            failureLog.setErrorMessage(truncate(exception.getMessage(), 1000));
            failureLog.setPayloadJson(writeJson(message));
            failureLog.setFailedAt(now);
            failureLog.setCreatedAt(now);
            businessEventFailureLogMapper.insertIgnore(failureLog);
        } catch (Exception logException) {
            log.error("Failed to save notification consume failure log: eventId={}",
                    message.eventId(), logException);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "未知错误";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
