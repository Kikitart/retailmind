package com.retailmind.server.service;

import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.InventoryRiskLevel;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.inventory.InventoryRiskCalculationInput;
import com.retailmind.server.domain.inventory.InventoryRiskCalculationResult;
import com.retailmind.server.domain.inventory.InventoryRiskCalculator;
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
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class InventoryRiskService {

    private static final int ANALYSIS_DAYS = 14;

    private final InventoryRiskMapper inventoryRiskMapper;
    private final InventoryRiskCalculator inventoryRiskCalculator;

    public InventoryRiskPageResponse queryRisks(InventoryRiskQuery query) {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(ANALYSIS_DAYS - 1L);

        List<CalculatedRisk> calculatedRisks = inventoryRiskMapper.selectRiskSources(
                        startDate,
                        endDate,
                        query.getStoreId(),
                        query.getCategoryId(),
                        normalizeKeyword(query.getKeyword())
                )
                .stream()
                .map(this::calculate)
                .toList();

        InventoryRiskSummaryResponse summary = buildSummary(calculatedRisks);
        InventoryRiskLevel requestedRiskLevel = parseRiskLevel(query.getRiskLevel());

        List<InventoryRiskItemResponse> filtered = calculatedRisks.stream()
                .filter(item -> requestedRiskLevel == null
                        || item.calculation().riskLevel() == requestedRiskLevel)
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
                startDate,
                endDate,
                summary,
                PageResponse.of(
                        pageRecords,
                        query.getPage(),
                        query.getSize(),
                        total
                )
        );
    }

    public InventoryRiskDetailResponse getRiskDetail(Long storeId, Long productId) {
        LocalDate endDate = LocalDate.now();
        LocalDate startDate = endDate.minusDays(ANALYSIS_DAYS - 1L);

        InventoryRiskSourceRow row = inventoryRiskMapper.selectRiskSourceDetail(
                startDate,
                endDate,
                storeId,
                productId
        );

        if (row == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "门店商品库存记录不存在");
        }

        CalculatedRisk calculatedRisk = calculate(row);
        InventoryRiskCalculationResult calculation = calculatedRisk.calculation();

        return new InventoryRiskDetailResponse(
                ANALYSIS_DAYS,
                startDate,
                endDate,
                toItemResponse(calculatedRisk),
                calculation.targetStockDays(),
                scale(calculation.expectedDemand()),
                calculation.quantityAfterMinimumOrder(),
                buildRiskReason(row, calculation),
                buildCalculationSteps(row, calculation)
        );
    }

    private CalculatedRisk calculate(InventoryRiskSourceRow row) {
        InventoryRiskCalculationInput input = new InventoryRiskCalculationInput(
                valueOrZero(row.getCurrentQuantity()),
                valueOrZero(row.getInTransitQuantity()),
                valueOrZero(row.getReservedQuantity()),
                valueOrZero(row.getAverageDailySales()),
                row.getLeadTimeDays(),
                row.getSafetyStockDays(),
                row.getPackSize(),
                row.getMinOrderQty()
        );
        return new CalculatedRisk(row, inventoryRiskCalculator.calculate(input));
    }

    private InventoryRiskItemResponse toItemResponse(CalculatedRisk calculatedRisk) {
        InventoryRiskSourceRow row = calculatedRisk.row();
        InventoryRiskCalculationResult calculation = calculatedRisk.calculation();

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
                .averageDailySales(scale(calculation.averageDailySales()))
                .sellableDays(scaleNullable(calculation.sellableDays()))
                .supplierId(row.getSupplierId())
                .supplierName(row.getSupplierName())
                .leadTimeDays(row.getLeadTimeDays())
                .safetyStockDays(row.getSafetyStockDays())
                .packSize(row.getPackSize())
                .minOrderQty(row.getMinOrderQty())
                .purchasePrice(scale(row.getPurchasePrice()))
                .riskLevel(calculation.riskLevel())
                .riskLevelName(calculation.riskLevel().getDisplayName())
                .rawReplenishmentQuantity(calculation.rawReplenishmentQuantity())
                .finalReplenishmentQuantity(calculation.finalReplenishmentQuantity())
                .build();
    }

    private InventoryRiskSummaryResponse buildSummary(List<CalculatedRisk> risks) {
        long high = count(risks, InventoryRiskLevel.HIGH);
        long medium = count(risks, InventoryRiskLevel.MEDIUM);
        long low = count(risks, InventoryRiskLevel.LOW);
        long noSales = count(risks, InventoryRiskLevel.NO_SALES);
        return new InventoryRiskSummaryResponse(risks.size(), high, medium, low, noSales);
    }

    private long count(List<CalculatedRisk> risks, InventoryRiskLevel level) {
        return risks.stream()
                .filter(item -> item.calculation().riskLevel() == level)
                .count();
    }

    private Comparator<CalculatedRisk> riskComparator() {
        return Comparator
                .comparingInt((CalculatedRisk item) -> riskRank(item.calculation().riskLevel()))
                .thenComparing(
                        item -> item.calculation().sellableDays(),
                        Comparator.nullsLast(BigDecimal::compareTo)
                )
                .thenComparing(item -> item.row().getStoreId())
                .thenComparing(item -> item.row().getProductId());
    }

    private int riskRank(InventoryRiskLevel level) {
        return switch (level) {
            case HIGH -> 0;
            case MEDIUM -> 1;
            case LOW -> 2;
            case NO_SALES -> 3;
        };
    }

    private InventoryRiskLevel parseRiskLevel(String riskLevel) {
        if (!StringUtils.hasText(riskLevel)) {
            return null;
        }

        try {
            return InventoryRiskLevel.valueOf(
                    riskLevel.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "riskLevel仅支持 HIGH、MEDIUM、LOW、NO_SALES"
            );
        }
    }

    private String buildRiskReason(
            InventoryRiskSourceRow row,
            InventoryRiskCalculationResult calculation
    ) {
        return switch (calculation.riskLevel()) {
            case HIGH -> "可售天数"
                    + format(calculation.sellableDays())
                    + "天，不高于供应商交货周期"
                    + row.getLeadTimeDays()
                    + "天，存在到货前缺货风险";
            case MEDIUM -> "可售天数"
                    + format(calculation.sellableDays())
                    + "天，高于交货周期但未超过目标库存周期"
                    + calculation.targetStockDays()
                    + "天";
            case LOW -> "可售天数"
                    + format(calculation.sellableDays())
                    + "天，超过目标库存周期"
                    + calculation.targetStockDays()
                    + "天";
            case NO_SALES -> "近14天日均销量为0，当前不判定缺货风险";
        };
    }

    private List<String> buildCalculationSteps(
            InventoryRiskSourceRow row,
            InventoryRiskCalculationResult calculation
    ) {
        List<String> steps = new ArrayList<>();
        steps.add("可用库存 = 当前库存"
                + valueOrZero(row.getCurrentQuantity())
                + " + 在途库存"
                + valueOrZero(row.getInTransitQuantity())
                + " - 预留库存"
                + valueOrZero(row.getReservedQuantity())
                + " = "
                + calculation.availableQuantity());

        if (calculation.riskLevel() == InventoryRiskLevel.NO_SALES) {
            steps.add("近14天日均销量为0，不计算可售天数和补货数量");
            return steps;
        }

        steps.add("可售天数 = 可用库存"
                + calculation.availableQuantity()
                + " ÷ 日均销量"
                + format(calculation.averageDailySales())
                + " = "
                + format(calculation.sellableDays())
                + "天");

        steps.add("目标库存天数 = 交货周期"
                + row.getLeadTimeDays()
                + " + 安全库存天数"
                + row.getSafetyStockDays()
                + " = "
                + calculation.targetStockDays()
                + "天");

        steps.add("预计需求量 = 日均销量"
                + format(calculation.averageDailySales())
                + " × 目标库存天数"
                + calculation.targetStockDays()
                + " = "
                + format(calculation.expectedDemand()));

        steps.add("原始补货量 = 向上取整(预计需求量 - 可用库存) = "
                + calculation.rawReplenishmentQuantity());

        if (calculation.rawReplenishmentQuantity() > 0) {
            steps.add("最小起订量修正后数量 = "
                    + calculation.quantityAfterMinimumOrder());

            steps.add("按照每箱"
                    + row.getPackSize()
                    + "件向上取整，最终建议补货"
                    + calculation.finalReplenishmentQuantity()
                    + "件");
        } else {
            steps.add("当前库存已覆盖目标周期，最终建议补货0件");
        }

        return steps;
    }

    private String normalizeKeyword(String keyword) {
        return StringUtils.hasText(keyword) ? keyword.trim() : null;
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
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
            InventoryRiskCalculationResult calculation
    ) {
    }
}
