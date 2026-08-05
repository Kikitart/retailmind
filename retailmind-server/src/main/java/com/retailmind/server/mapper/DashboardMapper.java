package com.retailmind.server.mapper;

import com.retailmind.server.dto.dashboard.RiskTrendPoint;
import com.retailmind.server.dto.dashboard.SalesForecastPoint;
import com.retailmind.server.dto.dashboard.StoreRiskRankingItem;
import com.retailmind.server.dto.dashboard.SupplierPerformanceItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@Mapper
public interface DashboardMapper {

    @Select("SELECT MAX(snapshot_date) FROM inventory_risk_snapshot")
    LocalDate selectLatestSnapshotDate();

    @Select("""
            SELECT COUNT(*)
            FROM replenishment_plan
            WHERE status = 'PENDING'
              AND (#{storeId} IS NULL OR store_id = #{storeId})
            """)
    long countPendingPlans(@Param("storeId") Long storeId);

    @Select("""
            SELECT COALESCE(SUM(poi.shipped_quantity - poi.received_quantity), 0)
            FROM purchase_order po
            INNER JOIN purchase_order_item poi ON poi.purchase_order_id = po.id
            WHERE po.status IN ('SHIPPED','PARTIALLY_RECEIVED')
              AND (#{storeId} IS NULL OR po.store_id = #{storeId})
            """)
    long sumPurchaseInTransit(@Param("storeId") Long storeId);

    @Select("""
            SELECT COALESCE(ROUND(SUM(i.current_quantity * p.cost_price), 2), 0)
            FROM inventory i
            INNER JOIN product p ON p.id = i.product_id
            WHERE (#{storeId} IS NULL OR i.store_id = #{storeId})
            """)
    BigDecimal sumInventoryValue(@Param("storeId") Long storeId);

    @Select("""
            SELECT COALESCE(ROUND(SUM(poi.received_quantity * poi.unit_purchase_price), 2), 0)
            FROM purchase_order po
            INNER JOIN purchase_order_item poi ON poi.purchase_order_id = po.id
            WHERE po.received_at >= #{monthStart}
              AND po.status IN ('PARTIALLY_RECEIVED','RECEIVED')
              AND (#{storeId} IS NULL OR po.store_id = #{storeId})
            """)
    BigDecimal sumMonthPurchaseAmount(
            @Param("storeId") Long storeId,
            @Param("monthStart") LocalDate monthStart
    );

    List<StoreRiskRankingItem> selectStoreRiskRanking(
            @Param("snapshotDate") LocalDate snapshotDate,
            @Param("limit") int limit
    );

    List<RiskTrendPoint> selectRiskTrend(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("storeId") Long storeId
    );

    List<SalesForecastPoint> selectSalesVsForecast(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("storeId") Long storeId
    );

    List<SupplierPerformanceItem> selectSupplierPerformance(
            @Param("startDate") LocalDate startDate,
            @Param("storeId") Long storeId,
            @Param("limit") int limit
    );
}
