package com.retailmind.server.domain.inventory;

import com.retailmind.server.common.enums.InventoryRiskLevel;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

class InventoryRiskCalculatorTest {

    private final InventoryRiskCalculator calculator = new InventoryRiskCalculator();

    @Test
    void shouldCalculateHighRiskAndRoundToFullPack() {
        InventoryRiskCalculationResult result = calculator.calculate(
                new InventoryRiskCalculationInput(
                        26,
                        0,
                        0,
                        BigDecimal.TEN,
                        5,
                        2,
                        7,
                        20,
                        40
                )
        );

        assertEquals(InventoryRiskLevel.HIGH, result.riskLevel());
        assertEquals(44, result.rawReplenishmentQuantity());
        assertEquals(44, result.quantityAfterMinimumOrder());
        assertEquals(60, result.finalReplenishmentQuantity());
    }

    @Test
    void shouldApplyMinimumOrderQuantity() {
        InventoryRiskCalculationResult result = calculator.calculate(
                new InventoryRiskCalculationInput(
                        52,
                        0,
                        0,
                        BigDecimal.TEN,
                        5,
                        2,
                        7,
                        10,
                        40
                )
        );

        assertEquals(InventoryRiskLevel.MEDIUM, result.riskLevel());
        assertEquals(18, result.rawReplenishmentQuantity());
        assertEquals(40, result.quantityAfterMinimumOrder());
        assertEquals(40, result.finalReplenishmentQuantity());
    }

    @Test
    void shouldReturnZeroWhenInventoryCoversTargetPeriod() {
        InventoryRiskCalculationResult result = calculator.calculate(
                new InventoryRiskCalculationInput(
                        100,
                        0,
                        0,
                        BigDecimal.TEN,
                        5,
                        2,
                        7,
                        20,
                        40
                )
        );

        assertEquals(InventoryRiskLevel.LOW, result.riskLevel());
        assertEquals(0, result.rawReplenishmentQuantity());
        assertEquals(0, result.finalReplenishmentQuantity());
    }

    @Test
    void shouldUsePlanningHorizonWhenItIsLongerThanLeadTimeAndSafetyStock() {
        InventoryRiskCalculationResult result = calculator.calculate(
                new InventoryRiskCalculationInput(
                        48,
                        0,
                        0,
                        new BigDecimal("7.36"),
                        4,
                        2,
                        7,
                        6,
                        6
                )
        );

        assertEquals(7, result.targetStockDays());
        assertEquals(4, result.rawReplenishmentQuantity());
        assertEquals(6, result.finalReplenishmentQuantity());
    }

    @Test
    void shouldKeepLongerBusinessProtectionPeriodWhenItExceedsPlanningHorizon() {
        InventoryRiskCalculationResult result = calculator.calculate(
                new InventoryRiskCalculationInput(
                        60,
                        0,
                        0,
                        BigDecimal.TEN,
                        8,
                        2,
                        7,
                        10,
                        10
                )
        );

        assertEquals(10, result.targetStockDays());
        assertEquals(40, result.rawReplenishmentQuantity());
        assertEquals(40, result.finalReplenishmentQuantity());
    }

    @Test
    void shouldMarkNoSalesAndSkipReplenishment() {
        InventoryRiskCalculationResult result = calculator.calculate(
                new InventoryRiskCalculationInput(
                        20,
                        0,
                        0,
                        BigDecimal.ZERO,
                        5,
                        2,
                        7,
                        20,
                        40
                )
        );

        assertEquals(InventoryRiskLevel.NO_SALES, result.riskLevel());
        assertNull(result.sellableDays());
        assertEquals(0, result.finalReplenishmentQuantity());
    }
}
