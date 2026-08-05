package com.retailmind.server.domain.forecast;

import com.retailmind.server.common.enums.DemandForecastMethod;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DemandForecastCalculatorTest {

    private final DemandForecastCalculator calculator = new DemandForecastCalculator();

    @Test
    void shouldCalculateMovingAverageForecast() {
        DemandForecastCalculationResult result = calculator.calculate(
                new DemandForecastCalculationInput(
                        14,
                        140,
                        BigDecimal.valueOf(1050),
                        BigDecimal.valueOf(105),
                        7,
                        DemandForecastMethod.MOVING_AVERAGE
                )
        );

        assertEquals(new BigDecimal("10.00000000"), result.forecastDailyAverage());
        assertEquals(70, result.forecastQuantity());
        assertTrue(result.dataSufficient());
    }

    @Test
    void shouldGiveMoreWeightToRecentRisingSales() {
        DemandForecastCalculationResult moving = calculator.calculate(
                new DemandForecastCalculationInput(
                        14,
                        105,
                        BigDecimal.valueOf(1015),
                        BigDecimal.valueOf(105),
                        7,
                        DemandForecastMethod.MOVING_AVERAGE
                )
        );
        DemandForecastCalculationResult weighted = calculator.calculate(
                new DemandForecastCalculationInput(
                        14,
                        105,
                        BigDecimal.valueOf(1015),
                        BigDecimal.valueOf(105),
                        7,
                        DemandForecastMethod.WEIGHTED_MOVING_AVERAGE
                )
        );

        assertEquals(53, moving.forecastQuantity());
        assertEquals(68, weighted.forecastQuantity());
        assertTrue(weighted.forecastQuantity() > moving.forecastQuantity());
    }

    @Test
    void shouldMarkInsufficientHistoryButStillReturnExplainableForecast() {
        DemandForecastCalculationResult result = calculator.calculate(
                new DemandForecastCalculationInput(
                        7,
                        70,
                        BigDecimal.valueOf(770),
                        BigDecimal.valueOf(77),
                        14,
                        DemandForecastMethod.WEIGHTED_MOVING_AVERAGE
                )
        );

        assertEquals(140, result.forecastQuantity());
        assertFalse(result.dataSufficient());
    }

    @Test
    void shouldReturnZeroForNoSales() {
        DemandForecastCalculationResult result = calculator.calculate(
                new DemandForecastCalculationInput(
                        14,
                        0,
                        BigDecimal.ZERO,
                        BigDecimal.valueOf(105),
                        7,
                        DemandForecastMethod.WEIGHTED_MOVING_AVERAGE
                )
        );

        assertEquals(0, result.forecastQuantity());
        assertEquals(BigDecimal.ZERO.setScale(8), result.forecastDailyAverage());
    }
}
