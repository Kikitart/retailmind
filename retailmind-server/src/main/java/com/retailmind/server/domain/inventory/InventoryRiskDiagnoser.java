package com.retailmind.server.domain.inventory;

import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class InventoryRiskDiagnoser {

    public InventoryRiskDiagnosisResult diagnose(InventoryRiskDiagnosisInput input) {
        validate(input);

        int targetStockDays = input.leadTimeDays() + input.safetyStockDays();
        int overstockThresholdDays = Math.max(30, targetStockDays * 2);
        int expectedStockAtHorizon = input.availableQuantity()
                - valueOrZero(input.forecastDemand())
                .setScale(0, RoundingMode.CEILING)
                .intValueExact();

        if (valueOrZero(input.forecastDailyAverage()).signum() <= 0) {
            InventoryRiskSeverity severity = input.availableQuantity() > 0
                    ? InventoryRiskSeverity.MEDIUM
                    : InventoryRiskSeverity.LOW;
            return new InventoryRiskDiagnosisResult(
                    InventoryRiskType.NO_SALES,
                    severity,
                    input.availableQuantity(),
                    overstockThresholdDays,
                    input.availableQuantity() > 0
                            ? "近14天无销量但仍有可用库存" + input.availableQuantity() + "件，存在库存占用"
                            : "近14天无销量且当前无可用库存",
                    input.availableQuantity() > 0
                            ? "暂停补货，检查商品状态、陈列和销售数据，必要时安排清理库存"
                            : "保持观察，不生成补货建议"
            );
        }

        BigDecimal sellableDays = input.sellableDays();
        boolean stockoutWithinHorizon = expectedStockAtHorizon < 0;
        if (sellableDays.compareTo(BigDecimal.valueOf(input.leadTimeDays())) <= 0
                || stockoutWithinHorizon) {
            return new InventoryRiskDiagnosisResult(
                    InventoryRiskType.STOCKOUT,
                    InventoryRiskSeverity.HIGH,
                    expectedStockAtHorizon,
                    overstockThresholdDays,
                    "可售天数"
                            + format(sellableDays)
                            + "天；未来"
                            + input.horizonDays()
                            + "天预测需求"
                            + format(input.forecastDemand())
                            + "件，预计期末库存"
                            + expectedStockAtHorizon
                            + "件",
                    "优先处理补货；进入后续决策阶段时先检查可调拨库存，再补充供应商采购"
            );
        }

        if (sellableDays.compareTo(BigDecimal.valueOf(targetStockDays)) <= 0) {
            return new InventoryRiskDiagnosisResult(
                    InventoryRiskType.LOW_STOCK,
                    InventoryRiskSeverity.MEDIUM,
                    expectedStockAtHorizon,
                    overstockThresholdDays,
                    "可售天数"
                            + format(sellableDays)
                            + "天，高于交货周期但未超过交货周期与安全库存合计"
                            + targetStockDays
                            + "天",
                    "建议提前补货并关注销量趋势，避免进入到货前缺货状态"
            );
        }

        if (sellableDays.compareTo(BigDecimal.valueOf(overstockThresholdDays)) > 0) {
            InventoryRiskSeverity severity = sellableDays.compareTo(
                    BigDecimal.valueOf((long) overstockThresholdDays * 2)
            ) >= 0 ? InventoryRiskSeverity.HIGH : InventoryRiskSeverity.MEDIUM;
            return new InventoryRiskDiagnosisResult(
                    InventoryRiskType.OVERSTOCK,
                    severity,
                    expectedStockAtHorizon,
                    overstockThresholdDays,
                    "可售天数"
                            + format(sellableDays)
                            + "天，超过积压阈值"
                            + overstockThresholdDays
                            + "天",
                    "暂停补货并检查促销、调拨或库存清理方案"
            );
        }

        return new InventoryRiskDiagnosisResult(
                InventoryRiskType.NORMAL,
                InventoryRiskSeverity.LOW,
                expectedStockAtHorizon,
                overstockThresholdDays,
                "可售天数"
                        + format(sellableDays)
                        + "天，能够覆盖目标库存周期且未达到积压阈值",
                "维持当前补货节奏并持续监测"
        );
    }

    private void validate(InventoryRiskDiagnosisInput input) {
        if (input == null) {
            throw new IllegalArgumentException("风险诊断输入不能为空");
        }
        if (input.availableQuantity() < 0) {
            throw new IllegalArgumentException("可用库存不能为负数");
        }
        if (valueOrZero(input.forecastDailyAverage()).signum() < 0
                || valueOrZero(input.forecastDemand()).signum() < 0) {
            throw new IllegalArgumentException("预测销量不能为负数");
        }
        if (input.leadTimeDays() <= 0 || input.safetyStockDays() < 0) {
            throw new IllegalArgumentException("交货周期和安全库存天数不合法");
        }
        if (input.horizonDays() != 7 && input.horizonDays() != 14) {
            throw new IllegalArgumentException("预测周期仅支持7天或14天");
        }
        if (valueOrZero(input.forecastDailyAverage()).signum() > 0 && input.sellableDays() == null) {
            throw new IllegalArgumentException("有销量时必须提供可售天数");
        }
    }

    private BigDecimal valueOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String format(BigDecimal value) {
        return value == null
                ? "-"
                : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
