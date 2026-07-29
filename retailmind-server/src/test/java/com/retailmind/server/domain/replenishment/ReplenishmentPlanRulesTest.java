package com.retailmind.server.domain.replenishment;

import com.retailmind.server.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class ReplenishmentPlanRulesTest {

    private final ReplenishmentPlanRules rules =
            new ReplenishmentPlanRules();

    @Test
    void shouldAcceptValidPackQuantity() {
        assertDoesNotThrow(
                () -> rules.validateRequestedQuantity(60, 40, 20)
        );
    }

    @Test
    void shouldRejectQuantityBelowMinimumOrder() {
        assertThrows(
                BusinessException.class,
                () -> rules.validateRequestedQuantity(20, 40, 20)
        );
    }

    @Test
    void shouldRejectQuantityNotAlignedToPackSize() {
        assertThrows(
                BusinessException.class,
                () -> rules.validateRequestedQuantity(50, 40, 20)
        );
    }

    @Test
    void shouldOnlyAllowDraftModification() {
        assertDoesNotThrow(() -> rules.requireDraft("DRAFT"));
        assertThrows(
                BusinessException.class,
                () -> rules.requireDraft("PENDING")
        );
    }

    @Test
    void shouldOnlyAllowPendingApproval() {
        assertDoesNotThrow(() -> rules.requirePending("PENDING"));
        assertThrows(
                BusinessException.class,
                () -> rules.requirePending("APPROVED")
        );
    }
}
