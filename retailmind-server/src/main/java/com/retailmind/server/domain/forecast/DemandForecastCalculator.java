package com.retailmind.server.domain.forecast;

import com.retailmind.server.common.enums.DemandForecastMethod;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Component
public class DemandForecastCalculator {

    public static final int REQUIRED_HISTORY_DAYS = 14;
    private static final int INTERNAL_SCALE = 8;

    public DemandForecastCalculationResult calculate(DemandForecastCalculationInput input) {
        validate(input);

        BigDecimal historyAverage = input.historyDays() == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(input.historyTotalQuantity())
                .divide(BigDecimal.valueOf(input.historyDays()), INTERNAL_SCALE, RoundingMode.HALF_UP);

        BigDecimal forecastDailyAverage = switch (input.method()) {
            case MOVING_AVERAGE -> historyAverage;
            case WEIGHTED_MOVING_AVERAGE -> calculateWeightedAverage(input);
        };

        int forecastQuantity = forecastDailyAverage
                .multiply(BigDecimal.valueOf(input.horizonDays()))
                .setScale(0, RoundingMode.CEILING)
                .intValueExact();

        return new DemandForecastCalculationResult(
                input.method(),
                input.horizonDays(),
                input.historyDays(),
                input.historyTotalQuantity(),
                historyAverage,
                forecastDailyAverage,
                forecastQuantity,
                input.historyDays() >= REQUIRED_HISTORY_DAYS,
                buildDescription(input, historyAverage, forecastDailyAverage, forecastQuantity)
        );
    }

    private BigDecimal calculateWeightedAverage(DemandForecastCalculationInput input) {
        BigDecimal weightedQuantitySum = valueOrZero(input.weightedQuantitySum());
        BigDecimal weightSum = valueOrZero(input.weightSum());
        if (weightSum.signum() <= 0) {
            return BigDecimal.ZERO;
        }
        return weightedQuantitySum.divide(weightSum, INTERNAL_SCALE, RoundingMode.HALF_UP);
    }

    private String buildDescription(
            DemandForecastCalculationInput input,
            BigDecimal historyAverage,
            BigDecimal forecastDailyAverage,
            int forecastQuantity
    ) {
        if (input.method() == DemandForecastMethod.MOVING_AVERAGE) {
            return "移动平均：历史总销量"
                    + input.historyTotalQuantity()
                    + " ÷ 历史天数"
                    + input.historyDays()
                    + " = 日均"
                    + format(historyAverage)
                    + "；未来"
                    + input.horizonDays()
                    + "天预测量 = 向上取整(日均 × 天数) = "
                    + forecastQuantity;
        }

        return "加权移动平均：越接近预测日的销量权重越高；加权销量和"
                + format(valueOrZero(input.weightedQuantitySum()))
                + " ÷ 权重和"
                + format(valueOrZero(input.weightSum()))
                + " = 预测日均"
                + format(forecastDailyAverage)
                + "；未来"
                + input.horizonDays()
                + "天预测量 = "
                + forecastQuantity;
    }

    private void validate(DemandForecastCalculationInput input) {
        if (input == null) {
            throw new IllegalArgumentException("预测输入不能为空");
        }
        if (input.historyDays() < 0 || input.historyDays() > REQUIRED_HISTORY_DAYS) {
            throw new IllegalArgumentException("历史天数必须在0到14之间");
        }
        if (input.historyTotalQuantity() < 0) {
            throw new IllegalArgumentException("历史销量不能为负数");
        }
        if (input.horizonDays() != 7 && input.horizonDays() != 14) {
            throw new IllegalArgumentException("预测周期仅支持7天或14天");
        }
        if (input.method() == null) {
            throw new IllegalArgumentException("预测方法不能为空");
        }
    }

    private BigDecimal valueOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String format(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }
}
