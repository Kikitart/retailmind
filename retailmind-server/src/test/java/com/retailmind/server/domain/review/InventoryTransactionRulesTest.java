package com.retailmind.server.domain.review;

import com.retailmind.server.common.enums.InventoryTransactionType;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InventoryTransactionRulesTest {

    private final InventoryTransactionRules rules = new InventoryTransactionRules();

    @Test
    void shouldAcceptPurchaseInboundChange() {
        assertDoesNotThrow(() -> rules.validate(command(
                20, 60, 80,
                60, -60, 0,
                0, 0, 0
        )));
    }

    @Test
    void shouldAcceptTransferOutWithReservedRelease() {
        assertDoesNotThrow(() -> rules.validate(command(
                100, -40, 60,
                0, 0, 0,
                40, -40, 0
        )));
    }

    @Test
    void shouldRejectInconsistentCurrentQuantity() {
        assertThrows(IllegalArgumentException.class, () -> rules.validate(command(
                20, 10, 35,
                0, 0, 0,
                0, 0, 0
        )));
    }

    @Test
    void shouldRejectNegativeAfterQuantity() {
        assertThrows(IllegalArgumentException.class, () -> rules.validate(command(
                10, -20, -10,
                0, 0, 0,
                0, 0, 0
        )));
    }

    @Test
    void shouldRejectNoQuantityChange() {
        assertThrows(IllegalArgumentException.class, () -> rules.validate(command(
                10, 0, 10,
                5, 0, 5,
                2, 0, 2
        )));
    }

    private InventoryTransactionCommand command(
            int beforeCurrent,
            int currentChange,
            int afterCurrent,
            int beforeInTransit,
            int inTransitChange,
            int afterInTransit,
            int beforeReserved,
            int reservedChange,
            int afterReserved
    ) {
        return new InventoryTransactionCommand(
                1L,
                1L,
                InventoryTransactionType.PURCHASE_INBOUND,
                beforeCurrent,
                currentChange,
                afterCurrent,
                beforeInTransit,
                inTransitChange,
                afterInTransit,
                beforeReserved,
                reservedChange,
                afterReserved,
                "PURCHASE_ORDER",
                1L,
                1L,
                "test-key-" + System.nanoTime(),
                "test",
                null,
                LocalDateTime.now()
        );
    }
}
