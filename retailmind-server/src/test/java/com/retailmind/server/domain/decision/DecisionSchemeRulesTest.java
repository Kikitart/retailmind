package com.retailmind.server.domain.decision;

import com.retailmind.server.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DecisionSchemeRulesTest {

    private final DecisionSchemeRules rules = new DecisionSchemeRules();

    @Test
    void shouldRequirePositiveBudget() {
        assertDoesNotThrow(() -> rules.validateBudget(new BigDecimal("5000")));
        assertThrows(BusinessException.class,
                () -> rules.validateBudget(BigDecimal.ZERO));
    }

    @Test
    void shouldAllowZeroToCancelAllocation() {
        assertDoesNotThrow(
                () -> rules.validateAllocatedQuantity(0, 60, 40, 20)
        );
    }

    @Test
    void shouldRejectAllocationAboveSuggestedQuantity() {
        assertThrows(
                BusinessException.class,
                () -> rules.validateAllocatedQuantity(80, 60, 40, 20)
        );
    }

    @Test
    void shouldRejectQuantityBelowRoundedMinimumOrder() {
        assertThrows(
                BusinessException.class,
                () -> rules.validateAllocatedQuantity(20, 60, 40, 20)
        );
    }

    @Test
    void shouldRequireDraftAndOwner() {
        assertDoesNotThrow(() -> rules.requireDraft("DRAFT"));
        assertThrows(BusinessException.class,
                () -> rules.requireDraft("CONVERTED"));
        assertDoesNotThrow(() -> rules.requireOwner(1L, 1L));
        assertThrows(BusinessException.class,
                () -> rules.requireOwner(1L, 2L));
    }
}
