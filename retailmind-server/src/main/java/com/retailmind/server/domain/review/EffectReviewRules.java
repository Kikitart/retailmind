package com.retailmind.server.domain.review;

import com.retailmind.server.common.enums.InventoryRiskType;
import com.retailmind.server.common.enums.ReplenishmentEffectStatus;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;

@Component
public class EffectReviewRules {

    public ReplenishmentEffectStatus resolveStatus(int expectedQuantity, int actualQuantity) {
        if (expectedQuantity < 0 || actualQuantity < 0) {
            throw new IllegalArgumentException("执行数量不能小于0");
        }
        if (actualQuantity == 0) {
            return ReplenishmentEffectStatus.NOT_STARTED;
        }
        if (actualQuantity < expectedQuantity) {
            return ReplenishmentEffectStatus.IN_PROGRESS;
        }
        return ReplenishmentEffectStatus.COMPLETED;
    }

    public boolean isStillShortage(InventoryRiskType riskType) {
        return riskType == InventoryRiskType.STOCKOUT
                || riskType == InventoryRiskType.LOW_STOCK;
    }

    public boolean isOverstock(InventoryRiskType riskType) {
        return riskType == InventoryRiskType.OVERSTOCK;
    }

    public BigDecimal percentage(int numerator, int denominator) {
        if (denominator <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return BigDecimal.valueOf(numerator)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(denominator), 2, RoundingMode.HALF_UP);
    }

    public ForecastAccuracyMetrics calculateForecastAccuracy(List<ForecastErrorSample> samples) {
        if (samples == null || samples.isEmpty()) {
            return new ForecastAccuracyMetrics(
                    0,
                    BigDecimal.ZERO.setScale(2),
                    BigDecimal.ZERO.setScale(2),
                    0,
                    0
            );
        }

        BigDecimal absoluteTotal = BigDecimal.ZERO;
        BigDecimal percentageTotal = BigDecimal.ZERO;
        int percentageSamples = 0;
        for (ForecastErrorSample sample : samples) {
            absoluteTotal = absoluteTotal.add(BigDecimal.valueOf(sample.absoluteError()));
            if (sample.percentageError() != null) {
                percentageTotal = percentageTotal.add(sample.percentageError());
                percentageSamples++;
            }
        }

        BigDecimal mae = absoluteTotal.divide(
                BigDecimal.valueOf(samples.size()),
                2,
                RoundingMode.HALF_UP
        );
        BigDecimal mape = percentageSamples == 0
                ? BigDecimal.ZERO.setScale(2)
                : percentageTotal.divide(
                        BigDecimal.valueOf(percentageSamples),
                        2,
                        RoundingMode.HALF_UP
                );
        return new ForecastAccuracyMetrics(
                samples.size(),
                mae,
                mape,
                percentageSamples,
                samples.size() - percentageSamples
        );
    }
}
