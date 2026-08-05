package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanListItemResponse;
import com.retailmind.server.entity.ReplenishmentPlan;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Mapper
public interface ReplenishmentPlanMapper extends BaseMapper<ReplenishmentPlan> {

    IPage<ReplenishmentPlanListItemResponse> selectPlanPage(
            Page<ReplenishmentPlanListItemResponse> page,
            @Param("keyword") String keyword,
            @Param("storeId") Long storeId,
            @Param("createdBy") Long createdBy,
            @Param("status") String status,
            @Param("sourceType") String sourceType,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    ReplenishmentPlanListItemResponse selectPlanHeader(
            @Param("planId") Long planId
    );

    @Select("""
            SELECT *
            FROM replenishment_plan
            WHERE id = #{planId}
            FOR UPDATE
            """)
    ReplenishmentPlan selectForUpdate(@Param("planId") Long planId);

    int submitIfDraft(
            @Param("planId") Long planId,
            @Param("submittedAt") LocalDateTime submittedAt
    );

    int completeIfPending(
            @Param("planId") Long planId,
            @Param("targetStatus") String targetStatus,
            @Param("completedAt") LocalDateTime completedAt
    );
}
