package com.retailmind.server.domain.transfer;

import com.retailmind.server.common.enums.InventoryRiskType;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferSuggestionAllocatorTest {

    private final TransferSuggestionAllocator allocator =
            new TransferSuggestionAllocator();

    @Test
    void shouldPrioritizeSameCityBeforeCrossCity() {
        TransferSuggestionPlan plan = allocator.allocate(
                40,
                10,
                List.of(
                        candidate(1L, false, InventoryRiskType.OVERSTOCK, 100),
                        candidate(2L, true, InventoryRiskType.NORMAL, 50)
                )
        );

        assertEquals(2L, plan.allocations().getFirst().sourceStoreId());
        assertEquals(40, plan.allocatedQuantity());
    }

    @Test
    void shouldPrioritizeOverstockBeforeNormalWithinSameCity() {
        TransferSuggestionPlan plan = allocator.allocate(
                30,
                10,
                List.of(
                        candidate(1L, true, InventoryRiskType.NORMAL, 50),
                        candidate(2L, true, InventoryRiskType.OVERSTOCK, 20)
                )
        );

        assertEquals(2L, plan.allocations().getFirst().sourceStoreId());
        assertEquals(20, plan.allocations().getFirst().allocatedQuantity());
        assertEquals(10, plan.allocations().get(1).allocatedQuantity());
    }

    @Test
    void shouldExcludeUnsafeStockoutAndLowStockSources() {
        TransferSuggestionPlan plan = allocator.allocate(
                30,
                10,
                List.of(
                        candidate(1L, true, InventoryRiskType.STOCKOUT, 100),
                        candidate(2L, true, InventoryRiskType.LOW_STOCK, 100),
                        candidate(3L, true, InventoryRiskType.NORMAL, 20)
                )
        );

        assertEquals(1, plan.allocations().size());
        assertEquals(3L, plan.allocations().getFirst().sourceStoreId());
        assertEquals(20, plan.allocatedQuantity());
        assertEquals(10, plan.unmetQuantity());
    }

    @Test
    void shouldRoundEveryAllocationDownToPackSize() {
        TransferSuggestionPlan plan = allocator.allocate(
                50,
                12,
                List.of(
                        candidate(1L, true, InventoryRiskType.OVERSTOCK, 35),
                        candidate(2L, true, InventoryRiskType.NORMAL, 30)
                )
        );

        assertEquals(List.of(24, 24), plan.allocations().stream()
                .map(TransferAllocation::allocatedQuantity)
                .toList());
        assertEquals(48, plan.allocatedQuantity());
        assertEquals(2, plan.unmetQuantity());
    }

    @Test
    void shouldUseMultipleSourcesWithoutExceedingRequestedQuantity() {
        TransferSuggestionPlan plan = allocator.allocate(
                70,
                10,
                List.of(
                        candidate(1L, true, InventoryRiskType.OVERSTOCK, 30),
                        candidate(2L, true, InventoryRiskType.NO_SALES, 20),
                        candidate(3L, false, InventoryRiskType.NORMAL, 50)
                )
        );

        assertEquals(70, plan.allocatedQuantity());
        assertEquals(0, plan.unmetQuantity());
        assertEquals(3, plan.allocations().size());
        assertTrue(plan.allocations().stream()
                .allMatch(item -> item.allocatedQuantity() % 10 == 0));
    }

    @Test
    void shouldKeepUnmetQuantityWhenSafeSupplyIsInsufficient() {
        TransferSuggestionPlan plan = allocator.allocate(
                100,
                20,
                List.of(candidate(1L, true, InventoryRiskType.OVERSTOCK, 55))
        );

        assertEquals(40, plan.allocatedQuantity());
        assertEquals(60, plan.unmetQuantity());
        assertEquals(40, plan.totalTransferableQuantity());
    }

    private TransferSourceCandidate candidate(
            Long storeId,
            boolean sameCity,
            InventoryRiskType riskType,
            int transferableQuantity
    ) {
        return new TransferSourceCandidate(
                storeId,
                "门店" + storeId,
                sameCity ? "上海" : "杭州",
                sameCity,
                riskType,
                transferableQuantity + 100,
                0,
                100,
                transferableQuantity,
                10,
                "测试保护线"
        );
    }
}
