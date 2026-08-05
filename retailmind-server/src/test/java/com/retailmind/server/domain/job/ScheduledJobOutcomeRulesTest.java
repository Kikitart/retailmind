package com.retailmind.server.domain.job;

import com.retailmind.server.common.enums.ScheduledJobStatus;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ScheduledJobOutcomeRulesTest {

    private final ScheduledJobOutcomeRules rules = new ScheduledJobOutcomeRules();

    @Test
    void emptyTaskWithoutFailureIsSuccess() {
        assertEquals(ScheduledJobStatus.SUCCESS, rules.resolve(0, 0, 0));
    }

    @Test
    void allSuccessfulIsSuccess() {
        assertEquals(ScheduledJobStatus.SUCCESS, rules.resolve(10, 10, 0));
    }

    @Test
    void mixedResultIsPartialSuccess() {
        assertEquals(ScheduledJobStatus.PARTIAL_SUCCESS, rules.resolve(10, 8, 2));
    }

    @Test
    void noSuccessWithFailureIsFailed() {
        assertEquals(ScheduledJobStatus.FAILED, rules.resolve(10, 0, 10));
    }

    @Test
    void negativeCountIsRejected() {
        assertThrows(IllegalArgumentException.class, () -> rules.resolve(-1, 0, 0));
    }

    @Test
    void processedCountCannotExceedTotal() {
        assertThrows(IllegalArgumentException.class, () -> rules.resolve(10, 9, 2));
    }
}
