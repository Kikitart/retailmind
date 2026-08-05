package com.retailmind.server.domain.decision;

import com.retailmind.server.common.enums.DecisionAllocationStatus;
import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DecisionBudgetAllocatorTest {

    private final DecisionBudgetAllocator allocator =
            new DecisionBudgetAllocator();

    @Test
    void shouldPrioritizeStockoutBeforeLowStock() {
        DecisionBudgetAllocation result = allocator.allocate(
                List.of(
                        candidate(2L, InventoryRiskType.LOW_STOCK,
                                InventoryRiskSeverity.HIGH, "1", "20", 20, 10, 10, "10"),
                        candidate(1L, InventoryRiskType.STOCKOUT,
                                InventoryRiskSeverity.MEDIUM, "2", "10", 20, 10, 10, "10")
                ),
                new BigDecimal("200")
        );

        assertEquals(1L, result.results().getFirst().candidate().productId());
        assertEquals(20, result.results().getFirst().allocatedQuantity());
        assertEquals(0, result.results().get(1).allocatedQuantity());
    }

    @Test
    void shouldAllocateFullQuantityWhenBudgetIsEnough() {
        DecisionBudgetAllocation result = allocator.allocate(
                List.of(candidate(1L, InventoryRiskType.STOCKOUT,
                        InventoryRiskSeverity.HIGH, "1", "10", 60, 20, 40, "5")),
                new BigDecimal("500")
        );

        DecisionAllocationResult item = result.results().getFirst();
        assertEquals(60, item.allocatedQuantity());
        assertEquals(DecisionAllocationStatus.FULL, item.allocationStatus());
        assertEquals(new BigDecimal("300.00"), result.allocatedAmount());
        assertEquals(new BigDecimal("200.00"), result.remainingBudget());
    }

    @Test
    void shouldPartiallyAllocateByPackAndMinimumOrder() {
        DecisionBudgetAllocation result = allocator.allocate(
                List.of(candidate(1L, InventoryRiskType.STOCKOUT,
                        InventoryRiskSeverity.HIGH, "1", "10", 100, 20, 40, "10")),
                new BigDecimal("650")
        );

        DecisionAllocationResult item = result.results().getFirst();
        assertEquals(60, item.allocatedQuantity());
        assertEquals(40, item.unmetQuantity());
        assertEquals(DecisionAllocationStatus.PARTIAL, item.allocationStatus());
        assertEquals(new BigDecimal("600.00"), result.allocatedAmount());
    }

    @Test
    void shouldNotAllocateWhenBudgetCannotReachMinimumExecutableQuantity() {
        DecisionBudgetAllocation result = allocator.allocate(
                List.of(candidate(1L, InventoryRiskType.STOCKOUT,
                        InventoryRiskSeverity.HIGH, "1", "10", 60, 20, 40, "10")),
                new BigDecimal("399")
        );

        DecisionAllocationResult item = result.results().getFirst();
        assertEquals(0, item.allocatedQuantity());
        assertEquals(DecisionAllocationStatus.UNFUNDED, item.allocationStatus());
        assertEquals(new BigDecimal("399.00"), result.remainingBudget());
    }

    @Test
    void shouldUseSellableDaysThenSalesForSameRiskAndSeverity() {
        DecisionBudgetAllocation result = allocator.allocate(
                List.of(
                        candidate(1L, InventoryRiskType.STOCKOUT,
                                InventoryRiskSeverity.HIGH, "3", "30", 20, 10, 10, "1"),
                        candidate(2L, InventoryRiskType.STOCKOUT,
                                InventoryRiskSeverity.HIGH, "1", "5", 20, 10, 10, "1"),
                        candidate(3L, InventoryRiskType.STOCKOUT,
                                InventoryRiskSeverity.HIGH, "3", "40", 20, 10, 10, "1")
                ),
                new BigDecimal("100")
        );

        assertEquals(List.of(2L, 3L, 1L), result.results().stream()
                .map(item -> item.candidate().productId())
                .toList());
    }

    @Test
    void shouldHandleVeryLargeBudgetWithoutIntegerOverflow() {
        DecisionBudgetAllocation result = allocator.allocate(
                List.of(candidate(1L, InventoryRiskType.STOCKOUT,
                        InventoryRiskSeverity.HIGH, "1", "10", 60, 20, 40, "0.01")),
                new BigDecimal("999999999999.99")
        );

        assertEquals(60, result.results().getFirst().allocatedQuantity());
        assertEquals(DecisionAllocationStatus.FULL,
                result.results().getFirst().allocationStatus());
    }

    @Test
    void shouldNeverExceedBudget() {
        DecisionBudgetAllocation result = allocator.allocate(
                List.of(
                        candidate(1L, InventoryRiskType.STOCKOUT,
                                InventoryRiskSeverity.HIGH, "1", "10", 60, 20, 40, "7.35"),
                        candidate(2L, InventoryRiskType.LOW_STOCK,
                                InventoryRiskSeverity.HIGH, "4", "8", 40, 10, 20, "8.20")
                ),
                new BigDecimal("500")
        );

        assertTrue(result.allocatedAmount().compareTo(new BigDecimal("500.00")) <= 0);
        assertEquals(
                new BigDecimal("500.00"),
                result.allocatedAmount().add(result.remainingBudget())
        );
    }

    private DecisionCandidate candidate(
            Long productId,
            InventoryRiskType riskType,
            InventoryRiskSeverity severity,
            String sellableDays,
            String forecastDailyAverage,
            int suggestedQuantity,
            int packSize,
            int minOrderQty,
            String unitPrice
    ) {
        return new DecisionCandidate(
                productId,
                riskType,
                severity,
                new BigDecimal(sellableDays),
                new BigDecimal(forecastDailyAverage),
                suggestedQuantity,
                packSize,
                minOrderQty,
                new BigDecimal(unitPrice)
        );
    }
}
