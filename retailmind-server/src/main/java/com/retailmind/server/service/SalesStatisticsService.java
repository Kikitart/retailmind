package com.retailmind.server.service;

import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.enums.SalesTrendDirection;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.dto.sales.SalesStatisticsResponse;
import com.retailmind.server.dto.sales.SalesTrendPointResponse;
import com.retailmind.server.dto.sales.WeekdaySalesPatternResponse;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.SalesDailyMapper;
import com.retailmind.server.mapper.StoreMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class SalesStatisticsService {

    private static final int WEEKDAY_ANALYSIS_DAYS = 56;

    private final ProductMapper productMapper;
    private final StoreMapper storeMapper;
    private final SalesDailyMapper salesDailyMapper;

    public SalesStatisticsResponse getStatistics(Long storeId, Long productId) {
        Product product = requireEnabledProduct(productId);
        Store store = requireEnabledStore(storeId);

        LocalDate endDate = LocalDate.now();
        LocalDate analysisStart = endDate.minusDays(WEEKDAY_ANALYSIS_DAYS - 1L);
        LocalDate effectiveStart = product.getLaunchDate() == null
                ? analysisStart
                : laterOf(analysisStart, product.getLaunchDate());

        List<SalesTrendPointResponse> sourcePoints = effectiveStart.isAfter(endDate)
                ? List.of()
                : salesDailyMapper.selectSalesTrend(storeId, productId, effectiveStart, endDate);

        Map<LocalDate, DailySales> salesByDate = aggregateByDate(sourcePoints);
        int last7 = sumQuantity(salesByDate, endDate.minusDays(6), endDate);
        int previous7 = sumQuantity(salesByDate, endDate.minusDays(13), endDate.minusDays(7));
        int last14 = sumQuantity(salesByDate, endDate.minusDays(13), endDate);
        int last30 = sumQuantity(salesByDate, endDate.minusDays(29), endDate);

        int days7 = availableDays(effectiveStart, endDate.minusDays(6), endDate);
        int days14 = availableDays(effectiveStart, endDate.minusDays(13), endDate);
        int days30 = availableDays(effectiveStart, endDate.minusDays(29), endDate);

        BigDecimal growthRate = calculateGrowthRate(last7, previous7);
        SalesTrendDirection trendDirection = classifyTrend(last7, previous7, last30, growthRate);

        return new SalesStatisticsResponse(
                storeId,
                store.getStoreName(),
                productId,
                product.getProductCode(),
                product.getProductName(),
                endDate,
                last7,
                previous7,
                last14,
                last30,
                average(last7, days7),
                average(last14, days14),
                average(last30, days30),
                growthRate,
                trendDirection,
                trendDirection.getDisplayName(),
                buildWeekdayPattern(salesByDate, effectiveStart, endDate),
                buildRecentTrend(salesByDate, effectiveStart, endDate, 30)
        );
    }

    private Map<LocalDate, DailySales> aggregateByDate(List<SalesTrendPointResponse> points) {
        Map<LocalDate, DailySales> result = new HashMap<>();
        for (SalesTrendPointResponse point : points) {
            if (point.getSaleDate() == null) {
                continue;
            }
            DailySales current = result.getOrDefault(
                    point.getSaleDate(),
                    new DailySales(0, BigDecimal.ZERO)
            );
            int quantity = current.quantity() + valueOrZero(point.getSaleQuantity());
            BigDecimal amount = current.amount().add(valueOrZero(point.getSaleAmount()));
            result.put(point.getSaleDate(), new DailySales(quantity, amount));
        }
        return result;
    }

    private List<WeekdaySalesPatternResponse> buildWeekdayPattern(
            Map<LocalDate, DailySales> salesByDate,
            LocalDate effectiveStart,
            LocalDate endDate
    ) {
        Map<DayOfWeek, Integer> totals = new EnumMap<>(DayOfWeek.class);
        Map<DayOfWeek, Integer> occurrences = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek dayOfWeek : DayOfWeek.values()) {
            totals.put(dayOfWeek, 0);
            occurrences.put(dayOfWeek, 0);
        }

        if (!effectiveStart.isAfter(endDate)) {
            for (LocalDate date = effectiveStart; !date.isAfter(endDate); date = date.plusDays(1)) {
                DayOfWeek dayOfWeek = date.getDayOfWeek();
                totals.merge(dayOfWeek, salesByDate.getOrDefault(
                        date,
                        new DailySales(0, BigDecimal.ZERO)
                ).quantity(), Integer::sum);
                occurrences.merge(dayOfWeek, 1, Integer::sum);
            }
        }

        List<WeekdaySalesPatternResponse> result = new ArrayList<>();
        for (DayOfWeek dayOfWeek : DayOfWeek.values()) {
            result.add(new WeekdaySalesPatternResponse(
                    dayOfWeek.getValue(),
                    chineseDayName(dayOfWeek),
                    average(totals.get(dayOfWeek), occurrences.get(dayOfWeek))
            ));
        }
        return result;
    }

    private List<SalesTrendPointResponse> buildRecentTrend(
            Map<LocalDate, DailySales> salesByDate,
            LocalDate effectiveStart,
            LocalDate endDate,
            int days
    ) {
        LocalDate requestedStart = endDate.minusDays(days - 1L);
        LocalDate startDate = laterOf(requestedStart, effectiveStart);
        if (startDate.isAfter(endDate)) {
            return List.of();
        }

        List<SalesTrendPointResponse> result = new ArrayList<>();
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            DailySales dailySales = salesByDate.getOrDefault(
                    date,
                    new DailySales(0, BigDecimal.ZERO)
            );
            SalesTrendPointResponse point = new SalesTrendPointResponse();
            point.setSaleDate(date);
            point.setSaleQuantity(dailySales.quantity());
            point.setSaleAmount(dailySales.amount().setScale(2, RoundingMode.HALF_UP));
            result.add(point);
        }
        return result;
    }

    private int sumQuantity(
            Map<LocalDate, DailySales> salesByDate,
            LocalDate startDate,
            LocalDate endDate
    ) {
        int total = 0;
        for (LocalDate date = startDate; !date.isAfter(endDate); date = date.plusDays(1)) {
            total += salesByDate.getOrDefault(
                    date,
                    new DailySales(0, BigDecimal.ZERO)
            ).quantity();
        }
        return total;
    }

    private int availableDays(
            LocalDate effectiveStart,
            LocalDate requestedStart,
            LocalDate endDate
    ) {
        LocalDate startDate = laterOf(effectiveStart, requestedStart);
        if (startDate.isAfter(endDate)) {
            return 0;
        }
        return Math.toIntExact(ChronoUnit.DAYS.between(startDate, endDate) + 1);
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

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private BigDecimal valueOrZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String chineseDayName(DayOfWeek dayOfWeek) {
        return switch (dayOfWeek) {
            case MONDAY -> "星期一";
            case TUESDAY -> "星期二";
            case WEDNESDAY -> "星期三";
            case THURSDAY -> "星期四";
            case FRIDAY -> "星期五";
            case SATURDAY -> "星期六";
            case SUNDAY -> "星期日";
        };
    }

    private record DailySales(int quantity, BigDecimal amount) {
    }
}
