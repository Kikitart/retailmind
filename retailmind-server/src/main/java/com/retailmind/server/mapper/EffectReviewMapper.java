package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.review.DecisionAdoptionItemResponse;
import com.retailmind.server.dto.review.ForecastAccuracyAggregateRow;
import com.retailmind.server.dto.review.ForecastAccuracyRecordResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface EffectReviewMapper {

    IPage<ForecastAccuracyRecordResponse> selectForecastAccuracyPage(
            Page<ForecastAccuracyRecordResponse> page,
            @Param("storeId") Long storeId,
            @Param("productId") Long productId,
            @Param("method") String method,
            @Param("horizonDays") Integer horizonDays,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    ForecastAccuracyAggregateRow selectForecastAccuracySummary(
            @Param("storeId") Long storeId,
            @Param("productId") Long productId,
            @Param("method") String method,
            @Param("horizonDays") Integer horizonDays,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    List<DecisionAdoptionItemResponse> selectDecisionAdoptionRows(
            @Param("storeId") Long storeId,
            @Param("createdBy") Long createdBy,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
