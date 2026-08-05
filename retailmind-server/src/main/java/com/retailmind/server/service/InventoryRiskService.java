package com.retailmind.server.service;

import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.DemandForecastMethod;
import com.retailmind.server.common.enums.InventoryRiskLevel;
import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.enums.SalesTrendDirection;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.forecast.DemandForecastCalculationInput;
import com.retailmind.server.domain.forecast.DemandForecastCalculationResult;
import com.retailmind.server.domain.forecast.DemandForecastCalculator;
import com.retailmind.server.domain.inventory.InventoryRiskCalculationInput;
import com.retailmind.server.domain.inventory.InventoryRiskCalculationResult;
import com.retailmind.server.domain.inventory.InventoryRiskCalculator;
import com.retailmind.server.domain.inventory.InventoryRiskDiagnoser;
import com.retailmind.server.domain.inventory.InventoryRiskDiagnosisInput;
import com.retailmind.server.domain.inventory.InventoryRiskDiagnosisResult;
import com.retailmind.server.dto.inventory.InventoryRiskDetailResponse;
import com.retailmind.server.dto.inventory.InventoryRiskItemResponse;
import com.retailmind.server.dto.inventory.InventoryRiskPageResponse;
import com.retailmind.server.dto.inventory.InventoryRiskQuery;
import com.retailmind.server.dto.inventory.InventoryRiskSourceRow;
import com.retailmind.server.dto.inventory.InventoryRiskSummaryResponse;
import com.retailmind.server.mapper.InventoryRiskMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class InventoryRiskService {

    private static final int ANALYSIS_DAYS = 14;
    private static final int DEFAULT_FORECAST_HORIZON_DAYS = 7;
    private static final DemandForecastMethod DEFAULT_FORECAST_METHOD =
            DemandForecastMethod.MOVING_AVERAGE;

    private final InventoryRiskMapper inventoryRiskMapper;
    private final InventoryRiskCalculator inventoryRiskCalculator;
    private final DemandForecastCalculator demandForecastCalculator;
    private final InventoryRiskDiagnoser inventoryRiskDiagnoser;

    public InventoryRiskPageResponse queryRisks(InventoryRiskQuery query) {
        LocalDate endDate = LocalDate.now();
        LocalDate last7StartDate = endDate.minusDays(6);
        LocalDate last14StartDate = endDate.minusDays(13);
        LocalDate last30StartDate = endDate.minusDays(29);
        LocalDate forecastDate = endDate.plusDays(1);

        int horizonDays = resolveHorizonDays(query.getHorizonDays());
        DemandForecastMethod forecastMethod = parseForecastMethod(query.getForecastMethod());

        List<CalculatedRisk> calculatedRisks = inventoryRiskMapper.selectRiskSources(
                        last7StartDate,
                        last14StartDate,
                        last30StartDate,
                        endDate,
                        query.getStoreId(),
                        query.getCategoryId(),
                        normalizeKeyword(query.getKeyword())
                )
                .stream()
                .map(row -> calculate(
                        row,
                        last7StartDate,
                        last14StartDate,
                        last30StartDate,
                        endDate,
                        horizonDays,
                        forecastMethod
                ))
                .toList();

        InventoryRiskSummaryResponse summary = buildSummary(calculatedRisks);
        InventoryRiskLevel requestedRiskLevel = parseRiskLevel(query.getRiskLevel());
        InventoryRiskType requestedRiskType = parseRiskType(query.getRiskType());
        InventoryRiskSeverity requestedSeverity = parseSeverity(query.getSeverity());

        List<InventoryRiskItemResponse> filtered = calculatedRisks.stream()
                .filter(item -> requestedRiskLevel == null
                        || item.calculation().riskLevel() == requestedRiskLevel)
                .filter(item -> requestedRiskType == null
                        || item.diagnosis().riskType() == requestedRiskType)
                .filter(item -> requestedSeverity == null
                        || item.diagnosis().severity() == requestedSeverity)
                .sorted(riskComparator())
                .map(this::toItemResponse)
                .toList();

        long total = filtered.size();
        long offset = (long) (query.getPage() - 1) * query.getSize();
        List<InventoryRiskItemResponse> pageRecords;
        if (offset >= total) {
            pageRecords = List.of();
        } else {
            int fromIndex = Math.toIntExact(offset);
            int toIndex = (int) Math.min(total, offset + query.getSize());
            pageRecords = filtered.subList(fromIndex, toIndex);
        }

        return new InventoryRiskPageResponse(
                ANALYSIS_DAYS,
                last14StartDate,
                endDate,
                forecastDate,
                horizonDays,
                forecastMethod,
                forecastMethod.getDisplayName(),
                summary,
                PageResponse.of(
                        pageRecords,
                        query.getPage(),
                        query.getSize(),
                        total
                )
        );
    }

    public List<InventoryRiskItemResponse> listDecisionCandidates(
            Long storeId,
            Long categoryId,
            InventoryRiskType riskType,
            boolean onlyHighRisk,
            int horizonDays,
            DemandForecastMethod forecastMethod
    ) {
        InventoryRiskQuery query = new InventoryRiskQuery();
        query.setPage(1);
        query.setSize(10_000);
        query.setStoreId(storeId);
        query.setCategoryId(categoryId);
        query.setRiskType(riskType == null ? null : riskType.name());
        query.setSeverity(onlyHighRisk ? InventoryRiskSeverity.HIGH.name() : null);
        query.setHorizonDays(horizonDays);
        query.setForecastMethod(forecastMethod.name());

        return queryRisks(query).page().records().stream()
                .filter(item -> riskType != null
                        || item.getRiskType() == InventoryRiskType.STOCKOUT
                        || item.getRiskType() == InventoryRiskType.LOW_STOCK)
                .filter(item -> item.getFinalReplenishmentQuantity() > 0)
                .toList();
    }

    public InventoryRiskDetailResponse getRiskDetail(Long storeId, Long productId) {
        return getRiskDetail(
                storeId,
                productId,
                DEFAULT_FORECAST_HORIZON_DAYS,
                DEFAULT_FORECAST_METHOD.name()
        );
    }

    public InventoryRiskDetailResponse getRiskDetail(
            Long storeId,
            Long productId,
            Integer horizonDaysValue,
            String forecastMethodValue
    ) {
        LocalDate endDate = LocalDate.now();
        LocalDate last7StartDate = endDate.minusDays(6);
        LocalDate last14StartDate = endDate.minusDays(13);
        LocalDate last30StartDate = endDate.minusDays(29);
        int horizonDays = resolveHorizonDays(horizonDaysValue);
        DemandForecastMethod forecastMethod = parseForecastMethod(forecastMethodValue);

        InventoryRiskSourceRow row = inventoryRiskMapper.selectRiskSourceDetail(
                last7StartDate,
                last14StartDate,
                last30StartDate,
                endDate,
                storeId,
                productId
        );
        if (row == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "门店商品库存记录不存在");
        }

        CalculatedRisk calculatedRisk = calculate(
                row,
                last7StartDate,
                last14StartDate,
                last30StartDate,
                endDate,
                horizonDays,
                forecastMethod
        );
        InventoryRiskCalculationResult calculation = calculatedRisk.calculation();

        return new InventoryRiskDetailResponse(
                ANALYSIS_DAYS,
                last14StartDate,
                endDate,
                toItemResponse(calculatedRisk),
                calculation.targetStockDays(),
                scale(calculation.expectedDemand()),
                calculation.quantityAfterMinimumOrder(),
                calculatedRisk.diagnosis().riskReason(),
                calculatedRisk.forecast().calculationDescription(),
                buildCalculationSteps(calculatedRisk)
        );
    }

    private CalculatedRisk calculate(
            InventoryRiskSourceRow row,
            LocalDate last7StartDate,
            LocalDate last14StartDate,
            LocalDate last30StartDate,
            LocalDate endDate,
            int horizonDays,
            DemandForecastMethod forecastMethod
    ) {
        int historyDays = availableDays(row.getLaunchDate(), last14StartDate, endDate);
        BigDecimal weightSum = calculateWeightSum(historyDays);
        DemandForecastCalculationResult forecast = demandForecastCalculator.calculate(
                new DemandForecastCalculationInput(
                        historyDays,
                        valueOrZero(row.getSalesLast14Days()),
                        valueOrZero(row.getWeightedSales14Days()),
                        weightSum,
                        horizonDays,
                        forecastMethod
                )
        );

        InventoryRiskCalculationResult calculation = inventoryRiskCalculator.calculate(
                new InventoryRiskCalculationInput(
                        valueOrZero(row.getCurrentQuantity()),
                        valueOrZero(row.getInTransitQuantity()),
                        valueOrZero(row.getReservedQuantity()),
                        forecast.forecastDailyAverage(),
                        valueOrDefault(row.getLeadTimeDays(), 1),
                        valueOrZero(row.getSafetyStockDays()),
                        horizonDays,
                        valueOrDefault(row.getPackSize(), 1),
                        valueOrDefault(row.getMinOrderQty(), 1)
                )
        );

        InventoryRiskDiagnosisResult diagnosis = inventoryRiskDiagnoser.diagnose(
                new InventoryRiskDiagnosisInput(
                        calculation.availableQuantity(),
                        forecast.forecastDailyAverage(),
                        BigDecimal.valueOf(forecast.forecastQuantity()),
                        calculation.sellableDays(),
                        valueOrDefault(row.getLeadTimeDays(), 1),
                        valueOrZero(row.getSafetyStockDays()),
                        horizonDays
                )
        );

        int days7 = availableDays(row.getLaunchDate(), last7StartDate, endDate);
        int days14 = historyDays;
        int days30 = availableDays(row.getLaunchDate(), last30StartDate, endDate);
        BigDecimal growthRate = calculateGrowthRate(
                valueOrZero(row.getSalesLast7Days()),
                valueOrZero(row.getSalesPrevious7Days())
        );
        SalesTrendDirection salesTrend = classifyTrend(
                valueOrZero(row.getSalesLast7Days()),
                valueOrZero(row.getSalesPrevious7Days()),
                valueOrZero(row.getSalesLast30Days()),
                growthRate
        );

        return new CalculatedRisk(
                row,
                calculation,
                forecast,
                diagnosis,
                average(valueOrZero(row.getSalesLast7Days()), days7),
                average(valueOrZero(row.getSalesLast14Days()), days14),
                average(valueOrZero(row.getSalesLast30Days()), days30),
                growthRate,
                salesTrend
        );
    }

    private InventoryRiskItemResponse toItemResponse(CalculatedRisk calculatedRisk) {
        InventoryRiskSourceRow row = calculatedRisk.row();
        InventoryRiskCalculationResult calculation = calculatedRisk.calculation();
        DemandForecastCalculationResult forecast = calculatedRisk.forecast();
        InventoryRiskDiagnosisResult diagnosis = calculatedRisk.diagnosis();

        return InventoryRiskItemResponse.builder()
                .storeId(row.getStoreId())
                .storeName(row.getStoreName())
                .productId(row.getProductId())
                .productCode(row.getProductCode())
                .productName(row.getProductName())
                .categoryId(row.getCategoryId())
                .categoryName(row.getCategoryName())
                .currentQuantity(valueOrZero(row.getCurrentQuantity()))
                .inTransitQuantity(valueOrZero(row.getInTransitQuantity()))
                .reservedQuantity(valueOrZero(row.getReservedQuantity()))
                .availableQuantity(calculation.availableQuantity())
                .salesLast7Days(valueOrZero(row.getSalesLast7Days()))
                .salesPrevious7Days(valueOrZero(row.getSalesPrevious7Days()))
                .salesLast14Days(valueOrZero(row.getSalesLast14Days()))
                .salesLast30Days(valueOrZero(row.getSalesLast30Days()))
                .averageDailySales(scale(calculation.averageDailySales()))
                .averageDailySales7Days(calculatedRisk.average7Days())
                .averageDailySales14Days(calculatedRisk.average14Days())
                .averageDailySales30Days(calculatedRisk.average30Days())
                .weekOverWeekGrowthRate(calculatedRisk.growthRate())
                .salesTrend(calculatedRisk.salesTrend())
                .salesTrendName(calculatedRisk.salesTrend().getDisplayName())
                .forecastMethod(forecast.method())
                .forecastMethodName(forecast.method().getDisplayName())
                .forecastHorizonDays(forecast.horizonDays())
                .forecastDailyAverage(scale(forecast.forecastDailyAverage()))
                .forecastDemand(forecast.forecastQuantity())
                .forecastDataSufficient(forecast.dataSufficient())
                .expectedStockAtHorizon(diagnosis.expectedStockAtHorizon())
                .sellableDays(scaleNullable(calculation.sellableDays()))
                .supplierId(row.getSupplierId())
                .supplierName(row.getSupplierName())
                .leadTimeDays(valueOrDefault(row.getLeadTimeDays(), 1))
                .safetyStockDays(valueOrZero(row.getSafetyStockDays()))
                .packSize(valueOrDefault(row.getPackSize(), 1))
                .minOrderQty(valueOrDefault(row.getMinOrderQty(), 1))
                .purchasePrice(scale(row.getPurchasePrice()))
                .riskLevel(calculation.riskLevel())
                .riskLevelName(calculation.riskLevel().getDisplayName())
                .riskType(diagnosis.riskType())
                .riskTypeName(diagnosis.riskType().getDisplayName())
                .severity(diagnosis.severity())
                .severityName(diagnosis.severity().getDisplayName())
                .overstockThresholdDays(diagnosis.overstockThresholdDays())
                .riskReason(diagnosis.riskReason())
                .suggestedAction(diagnosis.suggestedAction())
                .rawReplenishmentQuantity(calculation.rawReplenishmentQuantity())
                .finalReplenishmentQuantity(calculation.finalReplenishmentQuantity())
                .build();
    }

    private InventoryRiskSummaryResponse buildSummary(List<CalculatedRisk> risks) {
        return new InventoryRiskSummaryResponse(
                risks.size(),
                countLegacy(risks, InventoryRiskLevel.HIGH),
                countLegacy(risks, InventoryRiskLevel.MEDIUM),
                countLegacy(risks, InventoryRiskLevel.LOW),
                countLegacy(risks, InventoryRiskLevel.NO_SALES),
                countType(risks, InventoryRiskType.STOCKOUT),
                countType(risks, InventoryRiskType.LOW_STOCK),
                countType(risks, InventoryRiskType.NORMAL),
                countType(risks, InventoryRiskType.OVERSTOCK)
        );
    }

    private long countLegacy(List<CalculatedRisk> risks, InventoryRiskLevel level) {
        return risks.stream()
                .filter(item -> item.calculation().riskLevel() == level)
                .count();
    }

    private long countType(List<CalculatedRisk> risks, InventoryRiskType type) {
        return risks.stream()
                .filter(item -> item.diagnosis().riskType() == type)
                .count();
    }

    private Comparator<CalculatedRisk> riskComparator() {
        return Comparator
                .comparingInt((CalculatedRisk item) -> severityRank(item.diagnosis().severity()))
                .thenComparingInt(item -> riskTypeRank(item.diagnosis().riskType()))
                .thenComparing(
                        item -> item.calculation().sellableDays(),
                        Comparator.nullsLast(BigDecimal::compareTo)
                )
                .thenComparing(item -> item.row().getStoreId())
                .thenComparing(item -> item.row().getProductId());
    }

    private int severityRank(InventoryRiskSeverity severity) {
        return switch (severity) {
            case HIGH -> 0;
            case MEDIUM -> 1;
            case LOW -> 2;
        };
    }

    private int riskTypeRank(InventoryRiskType type) {
        return switch (type) {
            case STOCKOUT -> 0;
            case LOW_STOCK -> 1;
            case OVERSTOCK -> 2;
            case NORMAL -> 3;
            case NO_SALES -> 4;
        };
    }

    private InventoryRiskLevel parseRiskLevel(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return InventoryRiskLevel.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "riskLevel仅支持 HIGH、MEDIUM、LOW、NO_SALES"
            );
        }
    }

    private InventoryRiskType parseRiskType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return InventoryRiskType.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "riskType仅支持 STOCKOUT、LOW_STOCK、NORMAL、OVERSTOCK、NO_SALES"
            );
        }
    }

    private InventoryRiskSeverity parseSeverity(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return InventoryRiskSeverity.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "severity仅支持 HIGH、MEDIUM、LOW"
            );
        }
    }

    private DemandForecastMethod parseForecastMethod(String value) {
        if (!StringUtils.hasText(value)) {
            return DEFAULT_FORECAST_METHOD;
        }
        try {
            return DemandForecastMethod.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "forecastMethod仅支持 MOVING_AVERAGE、WEIGHTED_MOVING_AVERAGE"
            );
        }
    }

    private int resolveHorizonDays(Integer value) {
        int horizonDays = value == null ? DEFAULT_FORECAST_HORIZON_DAYS : value;
        if (horizonDays != 7 && horizonDays != 14) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "horizonDays仅支持7或14");
        }
        return horizonDays;
    }

    private List<String> buildCalculationSteps(CalculatedRisk calculatedRisk) {
        InventoryRiskSourceRow row = calculatedRisk.row();
        InventoryRiskCalculationResult calculation = calculatedRisk.calculation();
        DemandForecastCalculationResult forecast = calculatedRisk.forecast();
        InventoryRiskDiagnosisResult diagnosis = calculatedRisk.diagnosis();

        List<String> steps = new ArrayList<>();
        steps.add("近7/14/30天销量分别为"
                + valueOrZero(row.getSalesLast7Days())
                + "/"
                + valueOrZero(row.getSalesLast14Days())
                + "/"
                + valueOrZero(row.getSalesLast30Days())
                + "件；前7天销量为"
                + valueOrZero(row.getSalesPrevious7Days())
                + "件，趋势="
                + calculatedRisk.salesTrend().getDisplayName());

        steps.add(forecast.calculationDescription());

        steps.add("可用库存 = 当前库存"
                + valueOrZero(row.getCurrentQuantity())
                + " + 在途库存"
                + valueOrZero(row.getInTransitQuantity())
                + " - 预留库存"
                + valueOrZero(row.getReservedQuantity())
                + " = "
                + calculation.availableQuantity());

        if (calculation.riskLevel() == InventoryRiskLevel.NO_SALES) {
            steps.add("预测日均销量为0，不计算可售天数和补货数量");
            steps.add("新版风险诊断="
                    + diagnosis.riskType().name()
                    + "，严重程度="
                    + diagnosis.severity().name());
            return steps;
        }

        steps.add("可售天数 = 可用库存"
                + calculation.availableQuantity()
                + " ÷ 预测日均销量"
                + format(calculation.averageDailySales())
                + " = "
                + format(calculation.sellableDays())
                + "天");

        steps.add("未来"
                + forecast.horizonDays()
                + "天预测需求="
                + forecast.forecastQuantity()
                + "件，预计期末库存="
                + diagnosis.expectedStockAtHorizon()
                + "件");

        int businessProtectionDays = valueOrDefault(row.getLeadTimeDays(), 1)
                + valueOrZero(row.getSafetyStockDays());
        steps.add("方案目标库存天数 = max(预测周期"
                + forecast.horizonDays()
                + "天, 交货周期"
                + valueOrDefault(row.getLeadTimeDays(), 1)
                + "天 + 安全库存"
                + valueOrZero(row.getSafetyStockDays())
                + "天 = "
                + businessProtectionDays
                + "天) = "
                + calculation.targetStockDays()
                + "天");

        steps.add("目标周期预计需求量 = 预测日均销量"
                + format(calculation.averageDailySales())
                + " × 目标库存天数"
                + calculation.targetStockDays()
                + " = "
                + format(calculation.expectedDemand()));

        steps.add("原始补货量 = 向上取整(目标周期预计需求量 - 可用库存) = "
                + calculation.rawReplenishmentQuantity());

        if (calculation.rawReplenishmentQuantity() > 0) {
            steps.add("最小起订量修正后数量 = "
                    + calculation.quantityAfterMinimumOrder());
            steps.add("按照每箱"
                    + valueOrDefault(row.getPackSize(), 1)
                    + "件向上取整，最终建议补货"
                    + calculation.finalReplenishmentQuantity()
                    + "件");
        } else {
            steps.add("当前库存已覆盖目标周期，最终建议补货0件");
        }

        steps.add("新版风险诊断="
                + diagnosis.riskType().name()
                + "，严重程度="
                + diagnosis.severity().name()
                + "；建议="
                + diagnosis.suggestedAction());
        return steps;
    }

    private int availableDays(LocalDate launchDate, LocalDate requestedStart, LocalDate endDate) {
        LocalDate startDate = launchDate == null || launchDate.isBefore(requestedStart)
                ? requestedStart
                : launchDate;
        if (startDate.isAfter(endDate)) {
            return 0;
        }
        return Math.toIntExact(ChronoUnit.DAYS.between(startDate, endDate) + 1);
    }

    private BigDecimal calculateWeightSum(int historyDays) {
        if (historyDays <= 0) {
            return BigDecimal.ZERO;
        }
        int firstWeight = DemandForecastCalculator.REQUIRED_HISTORY_DAYS - historyDays + 1;
        int lastWeight = DemandForecastCalculator.REQUIRED_HISTORY_DAYS;
        long sum = (long) (firstWeight + lastWeight) * historyDays / 2;
        return BigDecimal.valueOf(sum);
    }

    private BigDecimal calculateGrowthRate(int recent7, int previous7) {
        if (previous7 == 0) {
            return recent7 == 0 ? BigDecimal.ZERO.setScale(2) : null;
        }
        return BigDecimal.valueOf(recent7 - previous7)
                .multiply(BigDecimal.valueOf(100))
                .divide(BigDecimal.valueOf(previous7), 2, RoundingMode.HALF_UP);
    }

    private SalesTrendDirection classifyTrend(
            int recent7,
            int previous7,
            int last30,
            BigDecimal growthRate
    ) {
        if (last30 == 0) {
            return SalesTrendDirection.NO_SALES;
        }
        if (previous7 == 0 && recent7 > 0) {
            return SalesTrendDirection.RISING;
        }
        if (recent7 == 0 && previous7 > 0) {
            return SalesTrendDirection.FALLING;
        }
        if (growthRate != null && growthRate.compareTo(BigDecimal.TEN) >= 0) {
            return SalesTrendDirection.RISING;
        }
        if (growthRate != null && growthRate.compareTo(BigDecimal.TEN.negate()) <= 0) {
            return SalesTrendDirection.FALLING;
        }
        return SalesTrendDirection.STABLE;
    }

    private BigDecimal average(int total, int days) {
        if (days <= 0) {
            return BigDecimal.ZERO.setScale(2);
        }
        return BigDecimal.valueOf(total)
                .divide(BigDecimal.valueOf(days), 2, RoundingMode.HALF_UP);
    }

    private String normalizeKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? keyword.trim() : null;
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private int valueOrDefault(Integer value, int defaultValue) {
        return value == null || value <= 0 ? defaultValue : value;
    }

    private BigDecimal valueOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private BigDecimal scale(BigDecimal value) {
        return valueOrZero(value).setScale(2, RoundingMode.HALF_UP);
    }

    private BigDecimal scaleNullable(BigDecimal value) {
        return value == null ? null : value.setScale(2, RoundingMode.HALF_UP);
    }

    private String format(BigDecimal value) {
        return value == null
                ? "-"
                : value.setScale(2, RoundingMode.HALF_UP).toPlainString();
    }

    private record CalculatedRisk(
            InventoryRiskSourceRow row,
            InventoryRiskCalculationResult calculation,
            DemandForecastCalculationResult forecast,
            InventoryRiskDiagnosisResult diagnosis,
            BigDecimal average7Days,
            BigDecimal average14Days,
            BigDecimal average30Days,
            BigDecimal growthRate,
            SalesTrendDirection salesTrend
    ) {
    }
}
