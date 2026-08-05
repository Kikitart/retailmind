package com.retailmind.server.domain.decision;

import com.retailmind.server.common.enums.DecisionAllocationStatus;
import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class DecisionBudgetAllocator {

    public DecisionBudgetAllocation allocate(
            List<DecisionCandidate> candidates,
            BigDecimal budgetLimit
    ) {
        BigDecimal normalizedBudget = normalizeMoney(budgetLimit);
        List<DecisionCandidate> sorted = candidates.stream()
                .sorted(candidateComparator())
                .toList();

        List<DecisionAllocationResult> results = new ArrayList<>();
        BigDecimal remainingBudget = normalizedBudget;
        BigDecimal suggestedAmount = BigDecimal.ZERO;
        BigDecimal allocatedAmount = BigDecimal.ZERO;

        for (int index = 0; index < sorted.size(); index++) {
            DecisionCandidate candidate = sorted.get(index);
            BigDecimal unitPrice = normalizeMoney(candidate.unitPurchasePrice());
            BigDecimal candidateSuggestedAmount = unitPrice
                    .multiply(BigDecimal.valueOf(candidate.suggestedQuantity()))
                    .setScale(2, RoundingMode.HALF_UP);
            suggestedAmount = suggestedAmount.add(candidateSuggestedAmount);

            int allocatedQuantity = calculateAffordableQuantity(candidate, remainingBudget);
            BigDecimal candidateAllocatedAmount = unitPrice
                    .multiply(BigDecimal.valueOf(allocatedQuantity))
                    .setScale(2, RoundingMode.HALF_UP);
            remainingBudget = remainingBudget.subtract(candidateAllocatedAmount)
                    .max(BigDecimal.ZERO)
                    .setScale(2, RoundingMode.HALF_UP);
            allocatedAmount = allocatedAmount.add(candidateAllocatedAmount);

            int unmetQuantity = Math.max(0, candidate.suggestedQuantity() - allocatedQuantity);
            DecisionAllocationStatus status = resolveStatus(
                    candidate.suggestedQuantity(),
                    allocatedQuantity
            );

            results.add(new DecisionAllocationResult(
                    candidate,
                    index + 1,
                    allocatedQuantity,
                    unmetQuantity,
                    candidateSuggestedAmount,
                    candidateAllocatedAmount,
                    status,
                    buildPriorityReason(candidate),
                    buildAllocationReason(candidate, allocatedQuantity, remainingBudget, status)
            ));
        }

        return new DecisionBudgetAllocation(
                List.copyOf(results),
                suggestedAmount.setScale(2, RoundingMode.HALF_UP),
                allocatedAmount.setScale(2, RoundingMode.HALF_UP),
                remainingBudget.setScale(2, RoundingMode.HALF_UP)
        );
    }

    public Comparator<DecisionCandidate> candidateComparator() {
        return Comparator
                .comparingInt((DecisionCandidate item) -> riskTypeRank(item.riskType()))
                .thenComparingInt(item -> severityRank(item.severity()))
                .thenComparing(
                        DecisionCandidate::sellableDays,
                        Comparator.nullsLast(BigDecimal::compareTo)
                )
                .thenComparing(
                        DecisionCandidate::forecastDailyAverage,
                        Comparator.nullsLast(Comparator.reverseOrder())
                )
                .thenComparing(DecisionCandidate::productId);
    }

    private int calculateAffordableQuantity(
            DecisionCandidate candidate,
            BigDecimal remainingBudget
    ) {
        int suggestedQuantity = Math.max(0, candidate.suggestedQuantity());
        if (suggestedQuantity == 0) {
            return 0;
        }

        BigDecimal unitPrice = normalizeMoney(candidate.unitPurchasePrice());
        if (unitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return suggestedQuantity;
        }

        BigDecimal fullAmount = unitPrice.multiply(BigDecimal.valueOf(suggestedQuantity));
        if (remainingBudget.compareTo(fullAmount) >= 0) {
            return suggestedQuantity;
        }

        int packSize = positiveOrDefault(candidate.packSize(), 1);
        int minimumExecutableQuantity = roundUpToPack(
                positiveOrDefault(candidate.minOrderQty(), 1),
                packSize
        );

        BigDecimal affordableUnitsValue = remainingBudget
                .divide(unitPrice, 0, RoundingMode.DOWN);
        int affordableUnits = affordableUnitsValue.compareTo(
                BigDecimal.valueOf(suggestedQuantity)
        ) >= 0
                ? suggestedQuantity
                : affordableUnitsValue.intValueExact();
        int affordablePackedQuantity = affordableUnits / packSize * packSize;
        int allocatedQuantity = Math.min(suggestedQuantity, affordablePackedQuantity);

        return allocatedQuantity >= minimumExecutableQuantity
                ? allocatedQuantity
                : 0;
    }

    private DecisionAllocationStatus resolveStatus(
            int suggestedQuantity,
            int allocatedQuantity
    ) {
        if (allocatedQuantity <= 0) {
            return DecisionAllocationStatus.UNFUNDED;
        }
        if (allocatedQuantity >= suggestedQuantity) {
            return DecisionAllocationStatus.FULL;
        }
        return DecisionAllocationStatus.PARTIAL;
    }

    private String buildPriorityReason(DecisionCandidate candidate) {
        String sellableDaysText = candidate.sellableDays() == null
                ? "无可售天数"
                : candidate.sellableDays().setScale(2, RoundingMode.HALF_UP) + "天可售";
        return candidate.riskType().getDisplayName()
                + "，严重程度"
                + candidate.severity().getDisplayName()
                + "，"
                + sellableDaysText
                + "，预测日均销量"
                + normalizeDecimal(candidate.forecastDailyAverage());
    }

    private String buildAllocationReason(
            DecisionCandidate candidate,
            int allocatedQuantity,
            BigDecimal remainingBudget,
            DecisionAllocationStatus status
    ) {
        return switch (status) {
            case FULL -> "预算足够，按完整建议数量分配";
            case PARTIAL -> "预算不足以覆盖完整建议量，按最小起订量和整箱规则分配"
                    + allocatedQuantity
                    + "件";
            case UNFUNDED -> "剩余预算"
                    + remainingBudget.setScale(2, RoundingMode.HALF_UP)
                    + "元不足以满足最小可执行数量"
                    + roundUpToPack(
                    positiveOrDefault(candidate.minOrderQty(), 1),
                    positiveOrDefault(candidate.packSize(), 1)
            )
                    + "件";
        };
    }

    private int riskTypeRank(InventoryRiskType type) {
        if (type == InventoryRiskType.STOCKOUT) {
            return 0;
        }
        if (type == InventoryRiskType.LOW_STOCK) {
            return 1;
        }
        return 2;
    }

    private int severityRank(InventoryRiskSeverity severity) {
        return switch (severity) {
            case HIGH -> 0;
            case MEDIUM -> 1;
            case LOW -> 2;
        };
    }

    private int roundUpToPack(int quantity, int packSize) {
        return ((quantity + packSize - 1) / packSize) * packSize;
    }

    private int positiveOrDefault(int value, int defaultValue) {
        return value > 0 ? value : defaultValue;
    }

    private BigDecimal normalizeMoney(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2)
                : value.max(BigDecimal.ZERO).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal normalizeDecimal(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2)
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
