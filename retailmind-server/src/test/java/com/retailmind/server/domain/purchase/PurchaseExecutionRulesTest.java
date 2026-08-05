package com.retailmind.server.domain.purchase;

import com.retailmind.server.common.enums.PurchaseOrderStatus;
import com.retailmind.server.common.exception.BusinessException;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PurchaseExecutionRulesTest {

    private final PurchaseExecutionRules rules = new PurchaseExecutionRules();

    @Test
    void createdOrderCanBeConfirmed() {
        assertDoesNotThrow(() -> rules.requireConfirmable(PurchaseOrderStatus.CREATED.name()));
        assertThrows(BusinessException.class,
                () -> rules.requireConfirmable(PurchaseOrderStatus.CONFIRMED.name()));
    }

    @Test
    void confirmedOrderCanBeShipped() {
        assertDoesNotThrow(() -> rules.requireShippable(PurchaseOrderStatus.CONFIRMED.name()));
        assertThrows(BusinessException.class,
                () -> rules.requireShippable(PurchaseOrderStatus.SHIPPED.name()));
    }

    @Test
    void shippedAndPartialOrdersCanReceive() {
        assertDoesNotThrow(() -> rules.requireReceivable(PurchaseOrderStatus.SHIPPED.name()));
        assertDoesNotThrow(() -> rules.requireReceivable(PurchaseOrderStatus.PARTIALLY_RECEIVED.name()));
        assertThrows(BusinessException.class,
                () -> rules.requireReceivable(PurchaseOrderStatus.RECEIVED.name()));
    }

    @Test
    void onlyUnshippedOrdersCanBeCancelled() {
        assertDoesNotThrow(() -> rules.requireCancellable(PurchaseOrderStatus.CREATED.name()));
        assertDoesNotThrow(() -> rules.requireCancellable(PurchaseOrderStatus.CONFIRMED.name()));
        assertThrows(BusinessException.class,
                () -> rules.requireCancellable(PurchaseOrderStatus.SHIPPED.name()));
    }

    @Test
    void missingInboundRecordIsNotReused() {
        assertEquals(false, rules.shouldReuseInbound(10L, null));
    }

    @Test
    void sameOrderInboundRecordIsReused() {
        assertEquals(true, rules.shouldReuseInbound(10L, 10L));
    }

    @Test
    void idempotencyKeyCannotCrossOrders() {
        assertThrows(BusinessException.class,
                () -> rules.shouldReuseInbound(10L, 11L));
    }

    @Test
    void firstReceiptOfSixtyFromOneHundredIsPartial() {
        PurchaseReceiptDecision decision = rules.decideReceipt(List.of(
                new PurchaseReceiptItemState(1L, 100, 0, 60)
        ));
        assertEquals(60, decision.currentReceiptTotal());
        assertEquals(60, decision.cumulativeReceivedTotal());
        assertEquals(40, decision.remainingTotal());
        assertEquals(PurchaseOrderStatus.PARTIALLY_RECEIVED, decision.targetStatus());
    }

    @Test
    void secondReceiptOfFortyCompletesOrder() {
        PurchaseReceiptDecision decision = rules.decideReceipt(List.of(
                new PurchaseReceiptItemState(1L, 100, 60, 40)
        ));
        assertEquals(40, decision.currentReceiptTotal());
        assertEquals(100, decision.cumulativeReceivedTotal());
        assertEquals(0, decision.remainingTotal());
        assertEquals(PurchaseOrderStatus.RECEIVED, decision.targetStatus());
    }

    @Test
    void receiptAcrossMultipleItemsUsesWholeOrderCompletion() {
        PurchaseReceiptDecision decision = rules.decideReceipt(List.of(
                new PurchaseReceiptItemState(1L, 60, 60, 0),
                new PurchaseReceiptItemState(2L, 40, 0, 20)
        ));
        assertEquals(20, decision.currentReceiptTotal());
        assertEquals(80, decision.cumulativeReceivedTotal());
        assertEquals(20, decision.remainingTotal());
        assertEquals(PurchaseOrderStatus.PARTIALLY_RECEIVED, decision.targetStatus());
    }

    @Test
    void overReceiptIsRejected() {
        assertThrows(BusinessException.class, () -> rules.decideReceipt(List.of(
                new PurchaseReceiptItemState(1L, 100, 60, 41)
        )));
    }

    @Test
    void zeroReceiptIsRejected() {
        assertThrows(BusinessException.class, () -> rules.decideReceipt(List.of(
                new PurchaseReceiptItemState(1L, 100, 60, 0)
        )));
    }
}
