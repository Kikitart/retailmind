package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.DemandForecastMethod;
import com.retailmind.server.common.enums.ReplenishmentEffectStatus;
import com.retailmind.server.common.enums.ReplenishmentPlanStatus;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.review.EffectReviewRules;
import com.retailmind.server.dto.inventory.InventoryRiskDetailResponse;
import com.retailmind.server.dto.inventory.InventoryRiskItemResponse;
import com.retailmind.server.dto.review.DecisionAdoptionItemResponse;
import com.retailmind.server.dto.review.DecisionAdoptionQuery;
import com.retailmind.server.dto.review.DecisionAdoptionReviewResponse;
import com.retailmind.server.dto.review.DecisionAdoptionSummaryResponse;
import com.retailmind.server.dto.review.DecisionSchemeEffectLink;
import com.retailmind.server.dto.review.ForecastAccuracyAggregateRow;
import com.retailmind.server.dto.review.ForecastAccuracyQuery;
import com.retailmind.server.dto.review.ForecastAccuracyRecordResponse;
import com.retailmind.server.dto.review.ForecastAccuracyReviewResponse;
import com.retailmind.server.dto.review.ForecastAccuracySummaryResponse;
import com.retailmind.server.dto.review.ReplenishmentEffectQuery;
import com.retailmind.server.dto.review.ReplenishmentEffectRefreshResponse;
import com.retailmind.server.dto.review.ReplenishmentEffectResponse;
import com.retailmind.server.entity.ReplenishmentEffect;
import com.retailmind.server.entity.ReplenishmentItem;
import com.retailmind.server.entity.ReplenishmentPlan;
import com.retailmind.server.mapper.EffectReviewMapper;
import com.retailmind.server.mapper.ReplenishmentEffectMapper;
import com.retailmind.server.mapper.ReplenishmentItemMapper;
import com.retailmind.server.mapper.ReplenishmentPlanMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EffectReviewService {

    private final EffectReviewMapper effectReviewMapper;
    private final ReplenishmentEffectMapper replenishmentEffectMapper;
    private final ReplenishmentPlanMapper replenishmentPlanMapper;
    private final ReplenishmentItemMapper replenishmentItemMapper;
    private final InventoryRiskService inventoryRiskService;
    private final EffectReviewRules rules;
    private final ObjectMapper objectMapper;

    public ForecastAccuracyReviewResponse queryForecastAccuracy(
            ForecastAccuracyQuery query
    ) {
        validateDateRange(query.getStartDate(), query.getEndDate());
        String method = normalizeForecastMethod(query.getMethod());
        validateHorizonDays(query.getHorizonDays());

        Page<ForecastAccuracyRecordResponse> page =
                new Page<>(query.getPage(), query.getSize());
        IPage<ForecastAccuracyRecordResponse> result =
                effectReviewMapper.selectForecastAccuracyPage(
                        page,
                        query.getStoreId(),
                        query.getProductId(),
                        method,
                        query.getHorizonDays(),
                        query.getStartDate(),
                        query.getEndDate()
                );
        result.getRecords().forEach(this::enrichForecastMethodName);

        ForecastAccuracyAggregateRow aggregate =
                effectReviewMapper.selectForecastAccuracySummary(
                        query.getStoreId(),
                        query.getProductId(),
                        method,
                        query.getHorizonDays(),
                        query.getStartDate(),
                        query.getEndDate()
                );
        ForecastAccuracySummaryResponse summary = new ForecastAccuracySummaryResponse(
                longValue(aggregate == null ? null : aggregate.getEvaluatedCount()),
                longValue(aggregate == null ? null : aggregate.getTotalForecastQuantity()),
                longValue(aggregate == null ? null : aggregate.getTotalActualQuantity()),
                decimalValue(aggregate == null ? null : aggregate.getMae()),
                decimalValue(aggregate == null ? null : aggregate.getMape()),
                longValue(aggregate == null ? null : aggregate.getMapeSampleCount()),
                longValue(aggregate == null ? null : aggregate.getZeroActualExcludedCount())
        );
        return new ForecastAccuracyReviewResponse(
                summary,
                PageResponse.of(
                        result.getRecords(),
                        result.getCurrent(),
                        result.getSize(),
                        result.getTotal()
                )
        );
    }

    public PageResponse<ReplenishmentEffectResponse> queryReplenishmentEffects(
            ReplenishmentEffectQuery query,
            LoginUser loginUser
    ) {
        validateDateRange(query.getStartDate(), query.getEndDate());
        String reviewStatus = normalizeReviewStatus(query.getReviewStatus());
        Long planCreatedBy = "OPERATOR".equals(loginUser.getRoleCode())
                ? loginUser.getUserId()
                : null;
        Page<ReplenishmentEffectResponse> page =
                new Page<>(query.getPage(), query.getSize());
        IPage<ReplenishmentEffectResponse> result =
                replenishmentEffectMapper.selectEffectPage(
                        page,
                        query.getReplenishmentPlanId(),
                        query.getStoreId(),
                        query.getProductId(),
                        reviewStatus,
                        query.getStillShortage(),
                        query.getOverstock(),
                        planCreatedBy,
                        query.getStartDate(),
                        query.getEndDate()
                );
        result.getRecords().forEach(this::enrichEffectStatusName);
        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    public List<ReplenishmentEffectResponse> getPlanEffects(
            Long planId,
            LoginUser loginUser
    ) {
        ReplenishmentPlan plan = replenishmentPlanMapper.selectById(planId);
        if (plan == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "补货计划不存在");
        }
        requireReadablePlan(plan, loginUser);
        List<ReplenishmentEffectResponse> effects =
                replenishmentEffectMapper.selectPlanEffects(planId);
        effects.forEach(this::enrichEffectStatusName);
        return effects;
    }

    @Transactional
    public ReplenishmentEffectRefreshResponse refreshPlanEffects(Long planId) {
        ReplenishmentPlan plan = replenishmentPlanMapper.selectForUpdate(planId);
        if (plan == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "补货计划不存在");
        }
        if (!ReplenishmentPlanStatus.APPROVED.name().equals(plan.getStatus())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "只有已审批通过的补货计划可以复盘");
        }

        List<ReplenishmentItem> items = replenishmentItemMapper.selectList(
                new LambdaQueryWrapper<ReplenishmentItem>()
                        .eq(ReplenishmentItem::getPlanId, planId)
                        .orderByAsc(ReplenishmentItem::getId)
        );
        if (items.isEmpty()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "补货计划没有可复盘明细");
        }

        LocalDateTime now = LocalDateTime.now();
        for (ReplenishmentItem item : items) {
            refreshItem(plan, item, now);
        }

        List<ReplenishmentEffectResponse> effects =
                replenishmentEffectMapper.selectPlanEffects(planId);
        effects.forEach(this::enrichEffectStatusName);
        int completedItems = (int) effects.stream()
                .filter(item -> ReplenishmentEffectStatus.COMPLETED.name()
                        .equals(item.getReviewStatus()))
                .count();
        int stillShortageItems = (int) effects.stream()
                .filter(item -> Boolean.TRUE.equals(item.getStillShortage()))
                .count();
        int overstockItems = (int) effects.stream()
                .filter(item -> Boolean.TRUE.equals(item.getOverstock()))
                .count();
        return new ReplenishmentEffectRefreshResponse(
                plan.getId(),
                plan.getPlanNo(),
                effects.size(),
                completedItems,
                stillShortageItems,
                overstockItems,
                effects
        );
    }

    public DecisionAdoptionReviewResponse queryDecisionAdoption(
            DecisionAdoptionQuery query,
            LoginUser loginUser
    ) {
        validateDateRange(query.getStartDate(), query.getEndDate());
        Long createdBy = "OPERATOR".equals(loginUser.getRoleCode())
                ? loginUser.getUserId()
                : query.getCreatedBy();
        List<DecisionAdoptionItemResponse> rows =
                effectReviewMapper.selectDecisionAdoptionRows(
                        query.getStoreId(),
                        createdBy,
                        query.getStartDate(),
                        query.getEndDate()
                );

        int convertedSchemeCount = 0;
        int suggestedItems = 0;
        int adoptedItems = 0;
        int suggestedQuantity = 0;
        int adoptedQuantity = 0;
        int transferPlanned = 0;
        int purchasePlanned = 0;
        int transferReceived = 0;
        int purchaseReceived = 0;

        for (DecisionAdoptionItemResponse row : rows) {
            int rowSuggestedItems = valueOrZero(row.getSuggestedItemCount());
            int rowAdoptedItems = valueOrZero(row.getAdoptedItemCount());
            int rowSuggestedQuantity = valueOrZero(row.getSuggestedQuantity());
            int rowAdoptedQuantity = valueOrZero(row.getAdoptedQuantity());
            int rowTransferReceived = valueOrZero(row.getTransferReceivedQuantity());
            int rowPurchaseReceived = valueOrZero(row.getPurchaseReceivedQuantity());

            row.setItemAdoptionRate(rules.percentage(rowAdoptedItems, rowSuggestedItems));
            row.setQuantityAdoptionRate(rules.percentage(rowAdoptedQuantity, rowSuggestedQuantity));
            row.setActualFulfilledQuantity(rowTransferReceived + rowPurchaseReceived);
            row.setExecutionCompletionRate(rules.percentage(
                    row.getActualFulfilledQuantity(),
                    rowAdoptedQuantity
            ));

            if ("CONVERTED".equals(row.getStatus())) {
                convertedSchemeCount++;
            }
            suggestedItems += rowSuggestedItems;
            adoptedItems += rowAdoptedItems;
            suggestedQuantity += rowSuggestedQuantity;
            adoptedQuantity += rowAdoptedQuantity;
            transferPlanned += valueOrZero(row.getTransferPlannedQuantity());
            purchasePlanned += valueOrZero(row.getPurchasePlannedQuantity());
            transferReceived += rowTransferReceived;
            purchaseReceived += rowPurchaseReceived;
        }

        DecisionAdoptionSummaryResponse summary =
                new DecisionAdoptionSummaryResponse(
                        rows.size(),
                        convertedSchemeCount,
                        suggestedItems,
                        adoptedItems,
                        rules.percentage(adoptedItems, suggestedItems),
                        suggestedQuantity,
                        adoptedQuantity,
                        rules.percentage(adoptedQuantity, suggestedQuantity),
                        transferPlanned,
                        purchasePlanned,
                        transferReceived,
                        purchaseReceived,
                        rules.percentage(
                                transferReceived + purchaseReceived,
                                adoptedQuantity
                        )
                );
        return new DecisionAdoptionReviewResponse(summary, rows);
    }

    private void refreshItem(
            ReplenishmentPlan plan,
            ReplenishmentItem item,
            LocalDateTime evaluatedAt
    ) {
        ReplenishmentEffect existing = replenishmentEffectMapper.selectOne(
                new LambdaQueryWrapper<ReplenishmentEffect>()
                        .eq(ReplenishmentEffect::getReplenishmentItemId, item.getId())
                        .last("LIMIT 1")
        );
        DecisionSchemeEffectLink link = replenishmentEffectMapper.selectDecisionLink(
                plan.getId(),
                item.getProductId()
        );
        int purchaseReceived = valueOrZero(
                replenishmentEffectMapper.selectPurchaseReceivedQuantity(item.getId())
        );
        int transferReceived = link == null
                ? 0
                : valueOrZero(replenishmentEffectMapper.selectTransferReceivedQuantity(
                        link.getSchemeId(),
                        item.getProductId()
                ));
        int transferPlanned = link == null
                ? 0
                : valueOrZero(link.getTransferQuantity());
        int expectedQuantity = transferPlanned + valueOrZero(item.getApprovedQuantity());
        int actualReceived = purchaseReceived + transferReceived;

        InventoryRiskDetailResponse currentRisk =
                inventoryRiskService.getRiskDetail(plan.getStoreId(), item.getProductId());
        InventoryRiskItemResponse currentItem = currentRisk.item();
        String beforeRiskType = snapshotText(item.getCalcSnapshot(), "riskType");
        String beforeSeverity = snapshotText(item.getCalcSnapshot(), "severity");
        if (!StringUtils.hasText(beforeRiskType) && existing != null) {
            beforeRiskType = existing.getBeforeRiskType();
        }
        if (!StringUtils.hasText(beforeSeverity) && existing != null) {
            beforeSeverity = existing.getBeforeSeverity();
        }

        ReplenishmentEffect effect = existing == null
                ? new ReplenishmentEffect()
                : existing;
        if (effect.getId() == null) {
            effect.setCreatedAt(evaluatedAt);
        }
        effect.setReplenishmentPlanId(plan.getId());
        effect.setReplenishmentItemId(item.getId());
        effect.setDecisionSchemeId(link == null ? null : link.getSchemeId());
        effect.setDecisionSchemeItemId(link == null ? null : link.getDecisionItemId());
        effect.setStoreId(plan.getStoreId());
        effect.setProductId(item.getProductId());
        effect.setBeforeRiskType(beforeRiskType);
        effect.setBeforeSeverity(beforeSeverity);
        effect.setAfterRiskType(currentItem.getRiskType().name());
        effect.setAfterSeverity(currentItem.getSeverity().name());
        effect.setSuggestedQuantity(valueOrZero(item.getSuggestedQuantity()));
        effect.setRequestedQuantity(valueOrZero(item.getRequestedQuantity()));
        effect.setApprovedQuantity(valueOrZero(item.getApprovedQuantity()));
        effect.setTransferPlannedQuantity(transferPlanned);
        effect.setPurchaseReceivedQuantity(purchaseReceived);
        effect.setTransferReceivedQuantity(transferReceived);
        effect.setActualReceivedQuantity(actualReceived);
        effect.setExpectedExecutionQuantity(expectedQuantity);
        effect.setQuantityDeviation(actualReceived - valueOrZero(item.getSuggestedQuantity()));
        effect.setRequestDeviation(valueOrZero(item.getRequestedQuantity())
                + transferPlanned
                - valueOrZero(item.getSuggestedQuantity()));
        effect.setApprovalDeviation(valueOrZero(item.getApprovedQuantity())
                + transferPlanned
                - valueOrZero(item.getSuggestedQuantity()));
        effect.setStillShortage(rules.isStillShortage(currentItem.getRiskType()));
        effect.setOverstock(rules.isOverstock(currentItem.getRiskType()));
        effect.setReviewStatus(rules.resolveStatus(
                expectedQuantity,
                actualReceived
        ).name());
        effect.setReviewSnapshot(buildReviewSnapshot(
                plan,
                item,
                link,
                currentRisk,
                purchaseReceived,
                transferReceived,
                expectedQuantity,
                actualReceived,
                evaluatedAt
        ));
        effect.setEvaluatedAt(evaluatedAt);
        effect.setUpdatedAt(evaluatedAt);

        if (effect.getId() == null) {
            replenishmentEffectMapper.insert(effect);
        } else {
            replenishmentEffectMapper.updateById(effect);
        }
    }

    private String buildReviewSnapshot(
            ReplenishmentPlan plan,
            ReplenishmentItem item,
            DecisionSchemeEffectLink link,
            InventoryRiskDetailResponse currentRisk,
            int purchaseReceived,
            int transferReceived,
            int expectedQuantity,
            int actualReceived,
            LocalDateTime evaluatedAt
    ) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("replenishmentPlanId", plan.getId());
        snapshot.put("replenishmentItemId", item.getId());
        snapshot.put("decisionSchemeId", link == null ? null : link.getSchemeId());
        snapshot.put("decisionSchemeItemId", link == null ? null : link.getDecisionItemId());
        snapshot.put("storeId", plan.getStoreId());
        snapshot.put("productId", item.getProductId());
        snapshot.put("sourceCalculationSnapshot", item.getCalcSnapshot());
        snapshot.put("suggestedQuantity", valueOrZero(item.getSuggestedQuantity()));
        snapshot.put("requestedQuantity", valueOrZero(item.getRequestedQuantity()));
        snapshot.put("approvedQuantity", valueOrZero(item.getApprovedQuantity()));
        snapshot.put("transferPlannedQuantity", link == null ? 0 : valueOrZero(link.getTransferQuantity()));
        snapshot.put("purchasePlannedQuantity", valueOrZero(item.getApprovedQuantity()));
        snapshot.put("purchaseReceivedQuantity", purchaseReceived);
        snapshot.put("transferReceivedQuantity", transferReceived);
        snapshot.put("actualReceivedQuantity", actualReceived);
        snapshot.put("expectedExecutionQuantity", expectedQuantity);
        snapshot.put("afterRiskType", currentRisk.item().getRiskType().name());
        snapshot.put("afterSeverity", currentRisk.item().getSeverity().name());
        snapshot.put("afterAvailableQuantity", currentRisk.item().getAvailableQuantity());
        snapshot.put("afterSellableDays", currentRisk.item().getSellableDays());
        snapshot.put("afterForecastDemand", currentRisk.item().getForecastDemand());
        snapshot.put("evaluatedAt", evaluatedAt.toString());
        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, "补货效果快照保存失败");
        }
    }

    private String snapshotText(String json, String fieldName) {
        if (!StringUtils.hasText(json)) {
            return null;
        }
        try {
            JsonNode root = objectMapper.readTree(json);
            JsonNode value = root == null ? null : root.get(fieldName);
            return value == null || value.isNull() ? null : value.asText();
        } catch (JsonProcessingException exception) {
            return null;
        }
    }

    private void requireReadablePlan(ReplenishmentPlan plan, LoginUser loginUser) {
        if ("OPERATOR".equals(loginUser.getRoleCode())
                && !loginUser.getUserId().equals(plan.getCreatedBy())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能查看自己补货计划的效果复盘");
        }
    }

    private void enrichForecastMethodName(ForecastAccuracyRecordResponse response) {
        try {
            response.setMethodName(DemandForecastMethod.valueOf(response.getMethod()).getDisplayName());
        } catch (RuntimeException exception) {
            response.setMethodName(response.getMethod());
        }
    }

    private void enrichEffectStatusName(ReplenishmentEffectResponse response) {
        try {
            response.setReviewStatusName(
                    ReplenishmentEffectStatus.valueOf(response.getReviewStatus()).getDisplayName()
            );
        } catch (RuntimeException exception) {
            response.setReviewStatusName(response.getReviewStatus());
        }
    }

    private String normalizeForecastMethod(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return DemandForecastMethod.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            ).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "method仅支持 MOVING_AVERAGE、WEIGHTED_MOVING_AVERAGE"
            );
        }
    }

    private String normalizeReviewStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return ReplenishmentEffectStatus.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            ).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "reviewStatus仅支持 NOT_STARTED、IN_PROGRESS、COMPLETED"
            );
        }
    }

    private void validateHorizonDays(Integer value) {
        if (value != null && value != 7 && value != 14) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "horizonDays仅支持7或14");
        }
    }

    private void validateDateRange(java.time.LocalDate start, java.time.LocalDate end) {
        if (start != null && end != null && start.isAfter(end)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private long longValue(Long value) {
        return value == null ? 0L : value;
    }

    private BigDecimal decimalValue(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2)
                : value.setScale(2, RoundingMode.HALF_UP);
    }
}
