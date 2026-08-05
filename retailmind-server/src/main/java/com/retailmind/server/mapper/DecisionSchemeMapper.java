package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.decision.DecisionSchemeListItemResponse;
import com.retailmind.server.entity.DecisionScheme;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Mapper
public interface DecisionSchemeMapper extends BaseMapper<DecisionScheme> {

    IPage<DecisionSchemeListItemResponse> selectSchemePage(
            Page<DecisionSchemeListItemResponse> page,
            @Param("keyword") String keyword,
            @Param("storeId") Long storeId,
            @Param("createdBy") Long createdBy,
            @Param("status") String status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    DecisionSchemeListItemResponse selectSchemeHeader(
            @Param("schemeId") Long schemeId
    );

    DecisionScheme selectForUpdate(
            @Param("schemeId") Long schemeId
    );

    int markConvertedIfDraft(
            @Param("schemeId") Long schemeId,
            @Param("convertedPlanId") Long convertedPlanId,
            @Param("convertedTransferOrderCount") Integer convertedTransferOrderCount,
            @Param("convertedAt") LocalDateTime convertedAt
    );
}
