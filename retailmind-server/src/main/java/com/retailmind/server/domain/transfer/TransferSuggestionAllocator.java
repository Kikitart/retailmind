package com.retailmind.server.domain.transfer;

import com.retailmind.server.common.enums.InventoryRiskType;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class TransferSuggestionAllocator {

    public TransferSuggestionPlan allocate(
            int requestedQuantity,
            int packSize,
            List<TransferSourceCandidate> candidates
    ) {
        int normalizedPackSize = packSize > 0 ? packSize : 1;
        int normalizedRequested = Math.max(0, requestedQuantity);
        List<TransferSourceCandidate> eligible = candidates == null
                ? List.of()
                : candidates.stream()
                .filter(candidate -> candidate.transferableQuantity() >= normalizedPackSize)
                .filter(candidate -> isSafeSourceRisk(candidate.sourceRiskType()))
                .sorted(candidateComparator())
                .toList();

        int totalTransferable = eligible.stream()
                .mapToInt(candidate -> roundDown(candidate.transferableQuantity(), normalizedPackSize))
                .sum();
        int remaining = normalizedRequested;
        List<TransferAllocation> allocations = new ArrayList<>();

        for (TransferSourceCandidate candidate : eligible) {
            if (remaining < normalizedPackSize) {
                break;
            }
            int capacity = roundDown(candidate.transferableQuantity(), normalizedPackSize);
            int desired = Math.min(remaining, capacity);
            int allocated = roundDown(desired, normalizedPackSize);
            if (allocated <= 0) {
                continue;
            }
            remaining -= allocated;
            allocations.add(new TransferAllocation(
                    candidate.sourceStoreId(),
                    candidate.sourceStoreName(),
                    candidate.sourceCity(),
                    candidate.sameCity(),
                    candidate.sourceRiskType(),
                    candidate.currentQuantity(),
                    candidate.reservedQuantity(),
                    candidate.protectedQuantity(),
                    candidate.transferableQuantity(),
                    allocated,
                    normalizedPackSize,
                    buildReason(candidate, allocated)
            ));
        }

        int allocatedQuantity = normalizedRequested - remaining;
        return new TransferSuggestionPlan(
                normalizedRequested,
                totalTransferable,
                allocatedQuantity,
                Math.max(0, remaining),
                List.copyOf(allocations)
        );
    }

    public Comparator<TransferSourceCandidate> candidateComparator() {
        return Comparator
                .comparing(TransferSourceCandidate::sameCity).reversed()
                .thenComparingInt(candidate -> riskRank(candidate.sourceRiskType()))
                .thenComparing(
                        TransferSourceCandidate::transferableQuantity,
                        Comparator.reverseOrder()
                )
                .thenComparing(TransferSourceCandidate::sourceStoreId);
    }

    private boolean isSafeSourceRisk(InventoryRiskType type) {
        return type == InventoryRiskType.OVERSTOCK
                || type == InventoryRiskType.NO_SALES
                || type == InventoryRiskType.NORMAL;
    }

    private int riskRank(InventoryRiskType type) {
        if (type == InventoryRiskType.OVERSTOCK) {
            return 0;
        }
        if (type == InventoryRiskType.NO_SALES) {
            return 1;
        }
        if (type == InventoryRiskType.NORMAL) {
            return 2;
        }
        return 3;
    }

    private int roundDown(int quantity, int packSize) {
        return Math.max(0, quantity) / packSize * packSize;
    }

    private String buildReason(TransferSourceCandidate candidate, int allocated) {
        String cityReason = candidate.sameCity() ? "同城门店优先" : "跨城门店补充";
        return cityReason
                + "；调出门店风险="
                + candidate.sourceRiskType().getDisplayName()
                + "；保护库存="
                + candidate.protectedQuantity()
                + "件；本次分配="
                + allocated
                + "件";
    }
}
