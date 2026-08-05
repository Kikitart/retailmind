package com.retailmind.server.domain.review;

import com.retailmind.server.common.enums.InventoryRiskType;
import com.retailmind.server.common.enums.ReplenishmentEffectStatus;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EffectReviewRulesTest {

    private final EffectReviewRules rules = new EffectReviewRules();

    @Test
    void shouldResolveNotStartedWhenNothingArrived() {
        assertEquals(ReplenishmentEffectStatus.NOT_STARTED, rules.resolveStatus(100, 0));
    }

    @Test
    void shouldResolveInProgressForPartialArrival() {
        assertEquals(ReplenishmentEffectStatus.IN_PROGRESS, rules.resolveStatus(100, 60));
    }

    @Test
    void shouldResolveCompletedWhenExpectedQuantityReached() {
        assertEquals(ReplenishmentEffectStatus.COMPLETED, rules.resolveStatus(100, 100));
        assertEquals(ReplenishmentEffectStatus.COMPLETED, rules.resolveStatus(100, 110));
    }

    @Test
    void shouldRejectNegativeExecutionQuantity() {
        assertThrows(IllegalArgumentException.class, () -> rules.resolveStatus(-1, 0));
        assertThrows(IllegalArgumentException.class, () -> rules.resolveStatus(1, -1));
    }

    @Test
    void shouldRecognizeShortageAndOverstock() {
        assertTrue(rules.isStillShortage(InventoryRiskType.STOCKOUT));
        assertTrue(rules.isStillShortage(InventoryRiskType.LOW_STOCK));
        assertFalse(rules.isStillShortage(InventoryRiskType.NORMAL));
        assertTrue(rules.isOverstock(InventoryRiskType.OVERSTOCK));
        assertFalse(rules.isOverstock(InventoryRiskType.NO_SALES));
    }

    @Test
    void shouldCalculatePercentageSafely() {
        assertEquals(new BigDecimal("60.00"), rules.percentage(60, 100));
        assertEquals(new BigDecimal("0.00"), rules.percentage(10, 0));
    }

    @Test
    void shouldCalculateMaeAndMapeWithZeroActualExcluded() {
        ForecastAccuracyMetrics metrics = rules.calculateForecastAccuracy(List.of(
                new ForecastErrorSample(10, new BigDecimal("20.00")),
                new ForecastErrorSample(20, new BigDecimal("40.00")),
                new ForecastErrorSample(30, null)
        ));

        assertEquals(3, metrics.evaluatedCount());
        assertEquals(new BigDecimal("20.00"), metrics.mae());
        assertEquals(new BigDecimal("30.00"), metrics.mape());
        assertEquals(2, metrics.mapeSampleCount());
        assertEquals(1, metrics.zeroActualExcludedCount());
    }
}
