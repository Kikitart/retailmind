package com.retailmind.server.domain.inventory;

import com.retailmind.server.common.enums.InventoryRiskLevel;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class InventoryRiskCalculator {

    private static final int INTERNAL_SCALE = 8;

    public InventoryRiskCalculationResult calculate(InventoryRiskCalculationInput input) {
        validateInput(input);

        int availableQuantity = Math.max(
                0,
                input.currentQuantity()
                        + input.inTransitQuantity()
                        - input.reservedQuantity()
        );

        BigDecimal averageDailySales = input.averageDailySales() == null
                ? BigDecimal.ZERO
                : input.averageDailySales();

        int businessProtectionDays = input.leadTimeDays() + input.safetyStockDays();
        int targetStockDays = Math.max(
                input.planningHorizonDays(),
                businessProtectionDays
        );

        if (averageDailySales.signum() <= 0) {
            return new InventoryRiskCalculationResult(
                    availableQuantity,
                    BigDecimal.ZERO,
                    null,
                    targetStockDays,
                    BigDecimal.ZERO,
                    InventoryRiskLevel.NO_SALES,
                    0,
                    0,
                    0
            );
        }

        BigDecimal sellableDays = BigDecimal.valueOf(availableQuantity)
                .divide(averageDailySales, INTERNAL_SCALE, RoundingMode.HALF_UP);

        InventoryRiskLevel riskLevel;
        if (sellableDays.compareTo(BigDecimal.valueOf(input.leadTimeDays())) <= 0) {
            riskLevel = InventoryRiskLevel.HIGH;
        } else if (sellableDays.compareTo(BigDecimal.valueOf(targetStockDays)) <= 0) {
            riskLevel = InventoryRiskLevel.MEDIUM;
        } else {
            riskLevel = InventoryRiskLevel.LOW;
        }

        BigDecimal expectedDemand = averageDailySales
                .multiply(BigDecimal.valueOf(targetStockDays));

        BigDecimal rawGap = expectedDemand.subtract(BigDecimal.valueOf(availableQuantity));
        int rawReplenishmentQuantity = rawGap.signum() <= 0
                ? 0
                : rawGap.setScale(0, RoundingMode.CEILING).intValueExact();

        int quantityAfterMinimumOrder = rawReplenishmentQuantity == 0
                ? 0
                : Math.max(rawReplenishmentQuantity, input.minOrderQty());

        int finalReplenishmentQuantity = quantityAfterMinimumOrder == 0
                ? 0
                : roundUpToPack(quantityAfterMinimumOrder, input.packSize());

        return new InventoryRiskCalculationResult(
                availableQuantity,
                averageDailySales,
                sellableDays,
                targetStockDays,
                expectedDemand,
                riskLevel,
                rawReplenishmentQuantity,
                quantityAfterMinimumOrder,
                finalReplenishmentQuantity
        );
    }

    private int roundUpToPack(int quantity, int packSize) {
        return Math.multiplyExact(
                Math.floorDiv(Math.addExact(quantity, packSize - 1), packSize),
                packSize
        );
    }

    private void validateInput(InventoryRiskCalculationInput input) {
        if (input.currentQuantity() < 0
                || input.inTransitQuantity() < 0
                || input.reservedQuantity() < 0) {
            throw new IllegalArgumentException("库存数量不能为负数");
        }
        if (input.leadTimeDays() <= 0) {
            throw new IllegalArgumentException("交货周期必须大于0");
        }
        if (input.safetyStockDays() < 0) {
            throw new IllegalArgumentException("安全库存天数不能为负数");
        }
        if (input.planningHorizonDays() <= 0) {
            throw new IllegalArgumentException("方案预测周期必须大于0");
        }
        if (input.packSize() <= 0 || input.minOrderQty() <= 0) {
            throw new IllegalArgumentException("包装数量和最小起订量必须大于0");
        }
    }
}
