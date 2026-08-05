package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.review.DecisionSchemeEffectLink;
import com.retailmind.server.dto.review.ReplenishmentEffectResponse;
import com.retailmind.server.entity.ReplenishmentEffect;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface ReplenishmentEffectMapper extends BaseMapper<ReplenishmentEffect> {

    IPage<ReplenishmentEffectResponse> selectEffectPage(
            Page<ReplenishmentEffectResponse> page,
            @Param("replenishmentPlanId") Long replenishmentPlanId,
            @Param("storeId") Long storeId,
            @Param("productId") Long productId,
            @Param("reviewStatus") String reviewStatus,
            @Param("stillShortage") Boolean stillShortage,
            @Param("overstock") Boolean overstock,
            @Param("planCreatedBy") Long planCreatedBy,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    List<ReplenishmentEffectResponse> selectPlanEffects(
            @Param("planId") Long planId
    );

    DecisionSchemeEffectLink selectDecisionLink(
            @Param("planId") Long planId,
            @Param("productId") Long productId
    );

    Integer selectPurchaseReceivedQuantity(
            @Param("replenishmentItemId") Long replenishmentItemId
    );

    Integer selectTransferReceivedQuantity(
            @Param("schemeId") Long schemeId,
            @Param("productId") Long productId
    );
}
