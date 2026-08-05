package com.retailmind.server.domain.notification;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class NotificationRetryPolicyTest {

    private final NotificationRetryPolicy policy = new NotificationRetryPolicy();

    @Test
    void nullRetryCountShouldBeTreatedAsZero() {
        assertTrue(policy.shouldRetry(null));
        assertEquals(1, policy.nextRetryCount(null));
    }

    @Test
    void negativeRetryCountShouldBeTreatedAsZero() {
        assertTrue(policy.shouldRetry(-1));
        assertEquals(1, policy.nextRetryCount(-1));
    }

    @Test
    void firstFailureShouldRetry() {
        assertTrue(policy.shouldRetry(0));
        assertEquals(1, policy.nextRetryCount(0));
    }

    @Test
    void thirdAttemptStillAllowsFinalRetry() {
        assertTrue(policy.shouldRetry(2));
        assertEquals(3, policy.nextRetryCount(2));
    }

    @Test
    void maxRetryShouldMoveToDeadLetterQueue() {
        assertFalse(policy.shouldRetry(3));
    }
}
