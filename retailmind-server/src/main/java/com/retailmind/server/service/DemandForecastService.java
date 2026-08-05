package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.retailmind.server.common.enums.DemandForecastMethod;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.forecast.DemandForecastCalculationInput;
import com.retailmind.server.domain.forecast.DemandForecastCalculationResult;
import com.retailmind.server.domain.forecast.DemandForecastCalculator;
import com.retailmind.server.dto.forecast.DemandForecastCalculateRequest;
import com.retailmind.server.dto.forecast.DemandForecastComparisonResponse;
import com.retailmind.server.dto.forecast.DemandForecastResponse;
import com.retailmind.server.dto.forecast.ForecastEvaluationResponse;
import com.retailmind.server.dto.sales.SalesTrendPointResponse;
import com.retailmind.server.entity.DemandForecast;
import com.retailmind.server.entity.ForecastEvaluation;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.DemandForecastMapper;
import com.retailmind.server.mapper.ForecastEvaluationMapper;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.SalesDailyMapper;
import com.retailmind.server.mapper.StoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class DemandForecastService {

    private static final int DEFAULT_HORIZON_DAYS = 7;
    private static final DemandForecastMethod DEFAULT_METHOD = DemandForecastMethod.MOVING_AVERAGE;

    private final ProductMapper productMapper;
    private final StoreMapper storeMapper;
    private final SalesDailyMapper salesDailyMapper;
    private final DemandForecastMapper demandForecastMapper;
    private final ForecastEvaluationMapper forecastEvaluationMapper;
    private final DemandForecastCalculator demandForecastCalculator;

    public DemandForecastResponse preview(
            Long storeId,
            Long productId,
            LocalDate forecastDate,
            Integer horizonDays,
            String method
    ) {
        ForecastContext context = buildForecastContext(
                storeId,
                productId,
                resolveForecastDate(forecastDate),
                resolveHorizonDays(horizonDays),
                parseMethod(method)
        );
        return toResponse(context, null, false);
    }

    public DemandForecastComparisonResponse compare(
            Long storeId,
            Long productId,
            LocalDate forecastDate,
            Integer horizonDays
    ) {
        LocalDate resolvedDate = resolveForecastDate(forecastDate);
        int resolvedHorizon = resolveHorizonDays(horizonDays);
        ForecastContext moving = buildForecastContext(
                storeId,
                productId,
                resolvedDate,
                resolvedHorizon,
                DemandForecastMethod.MOVING_AVERAGE
        );
        ForecastContext weighted = buildForecastContext(
                storeId,
                productId,
                resolvedDate,
                resolvedHorizon,
                DemandForecastMethod.WEIGHTED_MOVING_AVERAGE
        );

        int difference = weighted.calculation().forecastQuantity()
                - moving.calculation().forecastQuantity();
        BigDecimal differenceRate = moving.calculation().forecastQuantity() == 0
                ? null
                : BigDecimal.valueOf(difference)
                .multiply(BigDecimal.valueOf(100))
                .divide(
                        BigDecimal.valueOf(moving.calculation().forecastQuantity()),
                        2,
                        RoundingMode.HALF_UP
                );

        return new DemandForecastComparisonResponse(
                storeId,
                productId,
                resolvedDate,
                resolvedHorizon,
                toResponse(moving, null, false),
                toResponse(weighted, null, false),
                difference,
                differenceRate
        );
    }

    @Transactional
    public DemandForecastResponse calculateAndSave(DemandForecastCalculateRequest request) {
        LocalDate forecastDate = resolveForecastDate(request.forecastDate());
        int horizonDays = resolveHorizonDays(request.horizonDays());
        DemandForecastMethod method = parseMethod(request.method());
        ForecastContext context = buildForecastContext(
                request.storeId(),
                request.productId(),
                forecastDate,
                horizonDays,
                method
        );

        DemandForecast entity = demandForecastMapper.selectOne(
                new LambdaQueryWrapper<DemandForecast>()
                        .eq(DemandForecast::getStoreId, request.storeId())
                        .eq(DemandForecast::getProductId, request.productId())
                        .eq(DemandForecast::getForecastDate, forecastDate)
                        .eq(DemandForecast::getHorizonDays, horizonDays)
                        .eq(DemandForecast::getMethod, method.name())
                        .last("LIMIT 1")
        );

        LocalDateTime now = LocalDateTime.now();
        if (entity == null) {
            entity = new DemandForecast();
            entity.setStoreId(request.storeId());
            entity.setProductId(request.productId());
            entity.setForecastDate(forecastDate);
            entity.setHorizonDays(horizonDays);
            entity.setMethod(method.name());
            entity.setCreatedAt(now);
        }

        applyCalculation(entity, context);
        entity.setUpdatedAt(now);
        if (entity.getId() == null) {
            demandForecastMapper.insert(entity);
        } else {
            demandForecastMapper.updateById(entity);
        }

        return toResponse(context, entity, true);
    }

    @Transactional
    public ForecastEvaluationResponse evaluate(Long forecastId) {
        DemandForecast forecast = demandForecastMapper.selectById(forecastId);
        if (forecast == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "预测记录不存在");
        }

        LocalDate actualStartDate = forecast.getForecastDate();
        LocalDate actualEndDate = actualStartDate.plusDays(forecast.getHorizonDays() - 1L);
        if (!actualEndDate.isBefore(LocalDate.now())) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "预测周期尚未完整结束，暂不能计算实际误差"
            );
        }

        List<SalesTrendPointResponse> actualPoints = salesDailyMapper.selectSalesTrend(
                forecast.getStoreId(),
                forecast.getProductId(),
                actualStartDate,
                actualEndDate
        );
        int actualQuantity = actualPoints.stream()
                .map(SalesTrendPointResponse::getSaleQuantity)
                .filter(value -> value != null)
                .mapToInt(Integer::intValue)
                .sum();
        int absoluteError = Math.abs(forecast.getForecastQuantity() - actualQuantity);
        BigDecimal percentageError;
        if (actualQuantity == 0) {
            percentageError = forecast.getForecastQuantity() == 0
                    ? BigDecimal.ZERO.setScale(2)
                    : null;
        } else {
            percentageError = BigDecimal.valueOf(absoluteError)
                    .multiply(BigDecimal.valueOf(100))
                    .divide(BigDecimal.valueOf(actualQuantity), 2, RoundingMode.HALF_UP);
        }

        ForecastEvaluation evaluation = forecastEvaluationMapper.selectOne(
                new LambdaQueryWrapper<ForecastEvaluation>()
                        .eq(ForecastEvaluation::getForecastId, forecastId)
                        .last("LIMIT 1")
        );
        LocalDateTime now = LocalDateTime.now();
        if (evaluation == null) {
            evaluation = new ForecastEvaluation();
            evaluation.setForecastId(forecastId);
            evaluation.setCreatedAt(now);
        }
        evaluation.setActualStartDate(actualStartDate);
        evaluation.setActualEndDate(actualEndDate);
        evaluation.setActualQuantity(actualQuantity);
        evaluation.setAbsoluteError(absoluteError);
        evaluation.setPercentageError(percentageError);
        evaluation.setEvaluatedAt(now);
        evaluation.setUpdatedAt(now);

        if (evaluation.getId() == null) {
            forecastEvaluationMapper.insert(evaluation);
        } else {
            forecastEvaluationMapper.updateById(evaluation);
        }

        return new ForecastEvaluationResponse(
                evaluation.getId(),
                forecastId,
                actualStartDate,
                actualEndDate,
                forecast.getForecastQuantity(),
                actualQuantity,
                absoluteError,
                percentageError,
                now
        );
    }

    private ForecastContext buildForecastContext(
            Long storeId,
            Long productId,
            LocalDate forecastDate,
            int horizonDays,
            DemandForecastMethod method
    ) {
        Product product = requireEnabledProduct(productId);
        Store store = requireEnabledStore(storeId);
        validateForecastDate(forecastDate);

        LocalDate fixedHistoryStart = forecastDate.minusDays(
                DemandForecastCalculator.REQUIRED_HISTORY_DAYS
        );
        LocalDate historyEnd = forecastDate.minusDays(1);
        LocalDate historyStart = product.getLaunchDate() == null
                ? fixedHistoryStart
                : laterOf(fixedHistoryStart, product.getLaunchDate());

        int historyDays = historyStart.isAfter(historyEnd)
                ? 0
                : Math.toIntExact(ChronoUnit.DAYS.between(historyStart, historyEnd) + 1);
        List<SalesTrendPointResponse> points = historyDays == 0
                ? List.of()
                : salesDailyMapper.selectSalesTrend(
                        storeId,
                        productId,
                        historyStart,
                        historyEnd
                );
        Map<LocalDate, Integer> quantityByDate = aggregateQuantity(points);

        int historyTotal = 0;
        BigDecimal weightedQuantitySum = BigDecimal.ZERO;
        BigDecimal weightSum = BigDecimal.ZERO;
        if (historyDays > 0) {
            for (LocalDate date = historyStart; !date.isAfter(historyEnd); date = date.plusDays(1)) {
                int quantity = quantityByDate.getOrDefault(date, 0);
                int weight = Math.toIntExact(ChronoUnit.DAYS.between(fixedHistoryStart, date) + 1);
                historyTotal += quantity;
                weightedQuantitySum = weightedQuantitySum.add(
                        BigDecimal.valueOf((long) quantity * weight)
                );
                weightSum = weightSum.add(BigDecimal.valueOf(weight));
            }
        }

        DemandForecastCalculationResult calculation = demandForecastCalculator.calculate(
                new DemandForecastCalculationInput(
                        historyDays,
                        historyTotal,
                        weightedQuantitySum,
                        weightSum,
                        horizonDays,
                        method
                )
        );

        return new ForecastContext(
                store,
                product,
                forecastDate,
                historyStart,
                historyEnd,
                calculation
        );
    }

    private void applyCalculation(DemandForecast entity, ForecastContext context) {
        DemandForecastCalculationResult calculation = context.calculation();
        entity.setHistoryStartDate(context.historyStartDate());
        entity.setHistoryEndDate(context.historyEndDate());
        entity.setHistoryDays(calculation.historyDays());
        entity.setHistoryTotalQuantity(calculation.historyTotalQuantity());
        entity.setHistoryAverageDailySales(scale4(calculation.historyAverageDailySales()));
        entity.setForecastDailyAverage(scale4(calculation.forecastDailyAverage()));
        entity.setForecastQuantity(calculation.forecastQuantity());
        entity.setDataSufficient(calculation.dataSufficient());
        entity.setCalculationDetail(calculation.calculationDescription());
    }

    private DemandForecastResponse toResponse(
            ForecastContext context,
            DemandForecast entity,
            boolean persisted
    ) {
        DemandForecastCalculationResult calculation = context.calculation();
        return new DemandForecastResponse(
                entity == null ? null : entity.getId(),
                context.store().getId(),
                context.store().getStoreName(),
                context.product().getId(),
                context.product().getProductCode(),
                context.product().getProductName(),
                context.forecastDate(),
                context.forecastDate().plusDays(calculation.horizonDays() - 1L),
                calculation.horizonDays(),
                calculation.method(),
                calculation.method().getDisplayName(),
                context.historyStartDate(),
                context.historyEndDate(),
                calculation.historyDays(),
                calculation.historyTotalQuantity(),
                scale2(calculation.historyAverageDailySales()),
                scale2(calculation.forecastDailyAverage()),
                calculation.forecastQuantity(),
                calculation.dataSufficient(),
                calculation.calculationDescription(),
                persisted,
                entity == null ? null : entity.getCreatedAt(),
                entity == null ? null : entity.getUpdatedAt()
        );
    }

    private Map<LocalDate, Integer> aggregateQuantity(List<SalesTrendPointResponse> points) {
        Map<LocalDate, Integer> result = new HashMap<>();
        for (SalesTrendPointResponse point : points) {
            if (point.getSaleDate() != null) {
                result.merge(
                        point.getSaleDate(),
                        point.getSaleQuantity() == null ? 0 : point.getSaleQuantity(),
                        Integer::sum
                );
            }
        }
        return result;
    }

    private DemandForecastMethod parseMethod(String method) {
        if (!StringUtils.hasText(method)) {
            return DEFAULT_METHOD;
        }
        try {
            return DemandForecastMethod.valueOf(method.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "method仅支持 MOVING_AVERAGE、WEIGHTED_MOVING_AVERAGE"
            );
        }
    }

    private int resolveHorizonDays(Integer horizonDays) {
        int resolved = horizonDays == null ? DEFAULT_HORIZON_DAYS : horizonDays;
        if (resolved != 7 && resolved != 14) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "horizonDays仅支持7或14");
        }
        return resolved;
    }

    private LocalDate resolveForecastDate(LocalDate forecastDate) {
        return forecastDate == null ? LocalDate.now().plusDays(1) : forecastDate;
    }

    private void validateForecastDate(LocalDate forecastDate) {
        if (forecastDate.isAfter(LocalDate.now().plusDays(1))) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "forecastDate不能晚于明天，避免使用不存在的未来历史数据"
            );
        }
    }

    private Product requireEnabledProduct(Long productId) {
        Product product = productMapper.selectById(productId);
        if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "商品不存在或已停用");
        }
        return product;
    }

    private Store requireEnabledStore(Long storeId) {
        Store store = storeMapper.selectById(storeId);
        if (store == null || !Boolean.TRUE.equals(store.getEnabled())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "门店不存在或已停用");
        }
        return store;
    }

    private LocalDate laterOf(LocalDate left, LocalDate right) {
        return left.isAfter(right) ? left : right;
    }

    private BigDecimal scale2(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal scale4(BigDecimal value) {
        return value.setScale(4, RoundingMode.HALF_UP);
    }

    private record ForecastContext(
            Store store,
            Product product,
            LocalDate forecastDate,
            LocalDate historyStartDate,
            LocalDate historyEndDate,
            DemandForecastCalculationResult calculation
    ) {
    }
}
