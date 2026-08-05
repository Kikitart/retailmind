package com.retailmind.server.domain.notification;

import org.springframework.stereotype.Component;

@Component
public class NotificationRetryPolicy {

    public static final int MAX_RETRY_COUNT = 3;

    public boolean shouldRetry(Integer currentRetryCount) {
        return normalize(currentRetryCount) < MAX_RETRY_COUNT;
    }

    public int nextRetryCount(Integer currentRetryCount) {
        return normalize(currentRetryCount) + 1;
    }

    private int normalize(Integer value) {
        return value == null || value < 0 ? 0 : value;
    }
}
