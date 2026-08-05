package com.retailmind.server.domain.inventory;

import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InventoryRiskDiagnoserTest {

    private final InventoryRiskDiagnoser diagnoser = new InventoryRiskDiagnoser();

    @Test
    void shouldDiagnoseStockoutWithinForecastHorizon() {
        InventoryRiskDiagnosisResult result = diagnoser.diagnose(
                new InventoryRiskDiagnosisInput(
                        50,
                        BigDecimal.TEN,
                        BigDecimal.valueOf(70),
                        BigDecimal.valueOf(5),
                        5,
                        2,
                        7
                )
        );

        assertEquals(InventoryRiskType.STOCKOUT, result.riskType());
        assertEquals(InventoryRiskSeverity.HIGH, result.severity());
        assertEquals(-20, result.expectedStockAtHorizon());
    }

    @Test
    void shouldNotDiagnoseStockoutWhenForecastHorizonIsExactlyCovered() {
        InventoryRiskDiagnosisResult result = diagnoser.diagnose(
                new InventoryRiskDiagnosisInput(
                        52,
                        new BigDecimal("7.43"),
                        BigDecimal.valueOf(52),
                        BigDecimal.valueOf(7),
                        4,
                        2,
                        7
                )
        );

        assertEquals(InventoryRiskType.NORMAL, result.riskType());
        assertEquals(0, result.expectedStockAtHorizon());
    }

    @Test
    void shouldDiagnoseLowStockWhenTargetCoverageIsInsufficient() {
        InventoryRiskDiagnosisResult result = diagnoser.diagnose(
                new InventoryRiskDiagnosisInput(
                        65,
                        BigDecimal.TEN,
                        BigDecimal.valueOf(60),
                        new BigDecimal("6.5"),
                        5,
                        2,
                        7
                )
        );

        assertEquals(InventoryRiskType.LOW_STOCK, result.riskType());
        assertEquals(InventoryRiskSeverity.MEDIUM, result.severity());
    }

    @Test
    void shouldDiagnoseOverstock() {
        InventoryRiskDiagnosisResult result = diagnoser.diagnose(
                new InventoryRiskDiagnosisInput(
                        500,
                        BigDecimal.valueOf(5),
                        BigDecimal.valueOf(35),
                        BigDecimal.valueOf(100),
                        5,
                        2,
                        7
                )
        );

        assertEquals(InventoryRiskType.OVERSTOCK, result.riskType());
        assertEquals(InventoryRiskSeverity.HIGH, result.severity());
    }

    @Test
    void shouldDiagnoseNoSalesWithoutCreatingReplenishmentPressure() {
        InventoryRiskDiagnosisResult result = diagnoser.diagnose(
                new InventoryRiskDiagnosisInput(
                        30,
                        BigDecimal.ZERO,
                        BigDecimal.ZERO,
                        null,
                        5,
                        2,
                        7
                )
        );

        assertEquals(InventoryRiskType.NO_SALES, result.riskType());
        assertEquals(InventoryRiskSeverity.MEDIUM, result.severity());
        assertEquals(30, result.expectedStockAtHorizon());
    }
}
