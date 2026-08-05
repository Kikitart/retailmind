package com.retailmind.server.service;

import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.dto.dashboard.DashboardMetricCards;
import com.retailmind.server.dto.dashboard.DashboardOverviewResponse;
import com.retailmind.server.dto.dashboard.RiskTrendPoint;
import com.retailmind.server.dto.dashboard.SalesForecastPoint;
import com.retailmind.server.dto.dashboard.StoreRiskRankingItem;
import com.retailmind.server.dto.dashboard.SupplierPerformanceItem;
import com.retailmind.server.dto.inventory.InventoryRiskPageResponse;
import com.retailmind.server.dto.inventory.InventoryRiskQuery;
import com.retailmind.server.mapper.DashboardMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final DashboardMapper dashboardMapper;
    private final InventoryRiskService inventoryRiskService;

    public DashboardOverviewResponse overview(
            Long storeId,
            Integer trendDays,
            Integer salesDays,
            Integer supplierDays
    ) {
        int resolvedTrendDays = resolveDays(trendDays, 30, 7, 90, "trendDays");
        int resolvedSalesDays = resolveDays(salesDays, 14, 7, 30, "salesDays");
        int resolvedSupplierDays = resolveDays(supplierDays, 90, 30, 365, "supplierDays");
        LocalDate today = LocalDate.now();

        InventoryRiskQuery riskQuery = new InventoryRiskQuery();
        riskQuery.setPage(1);
        riskQuery.setSize(1);
        riskQuery.setStoreId(storeId);
        riskQuery.setHorizonDays(7);
        riskQuery.setForecastMethod("MOVING_AVERAGE");
        InventoryRiskPageResponse liveRisk = inventoryRiskService.queryRisks(riskQuery);

        DashboardMetricCards cards = new DashboardMetricCards(
                liveRisk.summary().high(),
                liveRisk.summary().overstock(),
                dashboardMapper.countPendingPlans(storeId),
                dashboardMapper.sumPurchaseInTransit(storeId),
                defaultZero(dashboardMapper.sumInventoryValue(storeId)),
                defaultZero(dashboardMapper.sumMonthPurchaseAmount(
                        storeId,
                        today.withDayOfMonth(1)
                ))
        );

        LocalDate latestSnapshotDate = dashboardMapper.selectLatestSnapshotDate();
        List<StoreRiskRankingItem> ranking = latestSnapshotDate == null
                ? List.of()
                : dashboardMapper.selectStoreRiskRanking(latestSnapshotDate, 10);
        List<RiskTrendPoint> trend = dashboardMapper.selectRiskTrend(
                today.minusDays(resolvedTrendDays - 1L),
                today,
                storeId
        );
        List<SalesForecastPoint> salesVsForecast = dashboardMapper.selectSalesVsForecast(
                today.minusDays(resolvedSalesDays - 1L),
                today,
                storeId
        );
        List<SupplierPerformanceItem> supplierPerformance =
                dashboardMapper.selectSupplierPerformance(
                        today.minusDays(resolvedSupplierDays - 1L),
                        storeId,
                        10
                );

        return new DashboardOverviewResponse(
                cards,
                ranking,
                trend,
                salesVsForecast,
                supplierPerformance,
                LocalDateTime.now()
        );
    }

    private int resolveDays(
            Integer value,
            int defaultValue,
            int min,
            int max,
            String field
    ) {
        int resolved = value == null ? defaultValue : value;
        if (resolved < min || resolved > max) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    field + "范围必须为" + min + "～" + max
            );
        }
        return resolved;
    }

    private BigDecimal defaultZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO.setScale(2) : value;
    }
}
