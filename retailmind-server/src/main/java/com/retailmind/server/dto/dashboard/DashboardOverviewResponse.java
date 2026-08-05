package com.retailmind.server.dto.dashboard;

import java.time.LocalDateTime;
import java.util.List;

public record DashboardOverviewResponse(
        DashboardMetricCards cards,
        List<StoreRiskRankingItem> storeRiskRanking,
        List<RiskTrendPoint> riskTrend,
        List<SalesForecastPoint> salesVsForecast,
        List<SupplierPerformanceItem> supplierPerformance,
        LocalDateTime generatedAt
) {
}
