package com.retailmind.server.domain.agent;

import com.retailmind.server.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AgentTaskRulesTest {

    private final AgentTaskRules rules = new AgentTaskRules();

    @Test
    void ownerCanAccessOwnTask() {
        assertDoesNotThrow(() -> rules.requireOwner(1L, 1L, false));
    }

    @Test
    void operatorCannotAccessOtherUsersTask() {
        assertThrows(BusinessException.class, () -> rules.requireOwner(1L, 2L, false));
    }

    @Test
    void purchaserCanReadOtherUsersTask() {
        assertDoesNotThrow(() -> rules.requireOwner(1L, 2L, true));
    }

    @Test
    void createdTaskCanExecuteTool() {
        assertDoesNotThrow(() -> rules.requireExecutable("CREATED"));
    }

    @Test
    void runningTaskCanExecuteTool() {
        assertDoesNotThrow(() -> rules.requireExecutable("RUNNING"));
    }

    @Test
    void waitingTaskCannotExecuteReadTool() {
        assertThrows(BusinessException.class,
                () -> rules.requireExecutable("WAITING_CONFIRMATION"));
    }

    @Test
    void completedTaskCannotExecuteTool() {
        assertThrows(BusinessException.class, () -> rules.requireExecutable("SUCCEEDED"));
    }

    @Test
    void toolCallBelowLimitIsAllowed() {
        assertDoesNotThrow(() -> rules.requireToolCapacity(11, 12));
    }

    @Test
    void toolCallAtLimitIsRejected() {
        assertThrows(BusinessException.class, () -> rules.requireToolCapacity(12, 12));
    }

    @Test
    void onlyWaitingTaskCanConfirmWrite() {
        assertDoesNotThrow(() -> rules.requireWaitingConfirmation("WAITING_CONFIRMATION"));
        assertThrows(BusinessException.class, () -> rules.requireWaitingConfirmation("RUNNING"));
    }
}
