package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.ApprovalActionType;
import com.retailmind.server.common.enums.ReplenishmentPlanStatus;
import com.retailmind.server.common.enums.ReplenishmentSourceType;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.replenishment.ReplenishmentPlanRules;
import com.retailmind.server.dto.inventory.InventoryRiskDetailResponse;
import com.retailmind.server.dto.inventory.InventoryRiskItemResponse;
import com.retailmind.server.dto.replenishment.ApprovalDecisionRequest;
import com.retailmind.server.dto.replenishment.ApprovalRecordResponse;
import com.retailmind.server.dto.replenishment.CreateReplenishmentPlanRequest;
import com.retailmind.server.dto.replenishment.ReplenishmentItemRequest;
import com.retailmind.server.dto.replenishment.ReplenishmentItemResponse;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanDetailResponse;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanListItemResponse;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanQuery;
import com.retailmind.server.dto.replenishment.UpdateReplenishmentPlanRequest;
import com.retailmind.server.entity.ApprovalRecord;
import com.retailmind.server.entity.DecisionScheme;
import com.retailmind.server.entity.DecisionSchemeItem;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.ReplenishmentItem;
import com.retailmind.server.entity.ReplenishmentPlan;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.ApprovalRecordMapper;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.ReplenishmentItemMapper;
import com.retailmind.server.mapper.ReplenishmentPlanMapper;
import com.retailmind.server.mapper.StoreMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ReplenishmentPlanService {

    private static final DateTimeFormatter PLAN_NO_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmssSSS");

    private final ReplenishmentPlanMapper replenishmentPlanMapper;
    private final ReplenishmentItemMapper replenishmentItemMapper;
    private final ApprovalRecordMapper approvalRecordMapper;
    private final StoreMapper storeMapper;
    private final ProductMapper productMapper;
    private final InventoryRiskService inventoryRiskService;
    private final ReplenishmentPlanRules rules;
    private final BusinessEventPublisher businessEventPublisher;
    private final ObjectMapper objectMapper;

    public PageResponse<ReplenishmentPlanListItemResponse> queryPlans(
            ReplenishmentPlanQuery query
    ) {
        validateDateRange(query);
        String status = normalizeStatus(query.getStatus());
        String sourceType = normalizeSourceType(query.getSourceType());

        Page<ReplenishmentPlanListItemResponse> page =
                new Page<>(query.getPage(), query.getSize());

        IPage<ReplenishmentPlanListItemResponse> result =
                replenishmentPlanMapper.selectPlanPage(
                        page,
                        normalizeText(query.getKeyword()),
                        query.getStoreId(),
                        query.getCreatedBy(),
                        status,
                        sourceType,
                        query.getStartDate(),
                        query.getEndDate()
                );

        result.getRecords().forEach(this::enrichPlanNames);

        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    public ReplenishmentPlanDetailResponse getPlanDetailByPlanNo(String planNo) {
        String normalizedPlanNo = normalizeText(planNo);
        if (normalizedPlanNo == null) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "补货计划编号不能为空"
            );
        }

        ReplenishmentPlan plan = replenishmentPlanMapper.selectOne(
                new LambdaQueryWrapper<ReplenishmentPlan>()
                        .eq(ReplenishmentPlan::getPlanNo, normalizedPlanNo)
                        .last("LIMIT 1")
        );

        if (plan == null) {
            throw new BusinessException(
                    ResultCode.NOT_FOUND,
                    "补货计划不存在"
            );
        }

        return getPlanDetail(plan.getId());
    }

    public ReplenishmentPlanDetailResponse getPlanDetail(Long planId) {
        ReplenishmentPlanListItemResponse header =
                replenishmentPlanMapper.selectPlanHeader(planId);

        if (header == null) {
            throw new BusinessException(
                    ResultCode.NOT_FOUND,
                    "补货计划不存在"
            );
        }

        enrichPlanNames(header);

        List<ReplenishmentItemResponse> items =
                replenishmentItemMapper.selectPlanItems(planId);

        List<ApprovalRecordResponse> approvalRecords =
                approvalRecordMapper.selectPlanApprovalRecords(planId);

        approvalRecords.forEach(this::enrichApprovalActionName);

        return new ReplenishmentPlanDetailResponse(
                header,
                items,
                approvalRecords
        );
    }

    @Transactional
    public ReplenishmentPlanDetailResponse createPlan(
            CreateReplenishmentPlanRequest request,
            LoginUser loginUser
    ) {
        Store store = requireEnabledStore(request.storeId());
        ensureNoDuplicateProducts(request.items());

        ReplenishmentPlan plan = new ReplenishmentPlan();
        plan.setPlanNo(generatePlanNo());
        plan.setStoreId(store.getId());
        plan.setCreatedBy(loginUser.getUserId());
        plan.setSourceType(ReplenishmentSourceType.MANUAL.name());
        plan.setStatus(ReplenishmentPlanStatus.DRAFT.name());
        plan.setTotalItems(0);
        plan.setTotalQuantity(0);
        plan.setEstimatedAmount(BigDecimal.ZERO);
        plan.setRemark(normalizeText(request.remark()));

        replenishmentPlanMapper.insert(plan);

        List<ReplenishmentItem> items = buildPlanItems(
                plan.getId(),
                store.getId(),
                request.items()
        );

        items.forEach(replenishmentItemMapper::insert);
        applyTotals(plan, items);
        replenishmentPlanMapper.updateById(plan);

        return getPlanDetail(plan.getId());
    }

    @Transactional
    public ReplenishmentPlanDetailResponse createPlanFromAgent(
            Long agentTaskId,
            CreateReplenishmentPlanRequest request,
            LoginUser loginUser
    ) {
        if (agentTaskId == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "Agent任务ID不能为空");
        }

        ReplenishmentPlan existing = replenishmentPlanMapper.selectOne(
                new LambdaQueryWrapper<ReplenishmentPlan>()
                        .eq(ReplenishmentPlan::getSourceType, ReplenishmentSourceType.AGENT.name())
                        .eq(ReplenishmentPlan::getSourceTaskId, agentTaskId)
                        .last("LIMIT 1")
        );
        if (existing != null) {
            return getPlanDetail(existing.getId());
        }

        Store store = requireEnabledStore(request.storeId());
        ensureNoDuplicateProducts(request.items());

        ReplenishmentPlan plan = new ReplenishmentPlan();
        plan.setPlanNo(generatePlanNo());
        plan.setStoreId(store.getId());
        plan.setCreatedBy(loginUser.getUserId());
        plan.setSourceType(ReplenishmentSourceType.AGENT.name());
        plan.setSourceTaskId(agentTaskId);
        plan.setStatus(ReplenishmentPlanStatus.DRAFT.name());
        plan.setTotalItems(0);
        plan.setTotalQuantity(0);
        plan.setEstimatedAmount(BigDecimal.ZERO);
        plan.setRemark(normalizeText(request.remark()));
        replenishmentPlanMapper.insert(plan);

        List<ReplenishmentItem> items = buildPlanItems(
                plan.getId(),
                store.getId(),
                request.items()
        );
        items.forEach(replenishmentItemMapper::insert);
        applyTotals(plan, items);
        replenishmentPlanMapper.updateById(plan);
        return getPlanDetail(plan.getId());
    }

    @Transactional
    public ReplenishmentPlanDetailResponse createPlanFromDecisionScheme(
            DecisionScheme scheme,
            List<DecisionSchemeItem> decisionItems,
            LoginUser loginUser
    ) {
        Store store = requireEnabledStore(scheme.getStoreId());
        if (decisionItems == null || decisionItems.isEmpty()) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "决策方案没有可转换的已分配商品"
            );
        }

        ReplenishmentPlan plan = new ReplenishmentPlan();
        plan.setPlanNo(generatePlanNo());
        plan.setStoreId(store.getId());
        plan.setCreatedBy(loginUser.getUserId());
        plan.setSourceType(ReplenishmentSourceType.DECISION.name());
        plan.setSourceTaskId(null);
        plan.setStatus(ReplenishmentPlanStatus.DRAFT.name());
        plan.setTotalItems(0);
        plan.setTotalQuantity(0);
        plan.setEstimatedAmount(BigDecimal.ZERO);
        plan.setRemark(buildDecisionPlanRemark(scheme));
        replenishmentPlanMapper.insert(plan);

        Set<Long> productIds = new HashSet<>();
        List<ReplenishmentItem> items = new ArrayList<>();
        for (DecisionSchemeItem decisionItem : decisionItems) {
            if (!productIds.add(decisionItem.getProductId())) {
                throw new BusinessException(
                        ResultCode.BAD_REQUEST,
                        "决策方案中存在重复商品ID " + decisionItem.getProductId()
                );
            }

            Product product = productMapper.selectById(decisionItem.getProductId());
            if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
                throw new BusinessException(
                        ResultCode.BAD_REQUEST,
                        "商品ID " + decisionItem.getProductId() + " 不存在或已停用"
                );
            }

            int requestedQuantity = decisionItem.getPurchaseQuantity() != null
                    ? decisionItem.getPurchaseQuantity()
                    : decisionItem.getAllocatedQuantity() == null
                    ? 0
                    : decisionItem.getAllocatedQuantity();
            rules.validateRequestedQuantity(
                    requestedQuantity,
                    decisionItem.getMinOrderQty(),
                    decisionItem.getPackSize()
            );

            ReplenishmentItem item = new ReplenishmentItem();
            item.setPlanId(plan.getId());
            item.setProductId(decisionItem.getProductId());
            item.setSupplierId(decisionItem.getSupplierId());
            item.setSuggestedQuantity(decisionItem.getSuggestedQuantity());
            item.setRequestedQuantity(requestedQuantity);
            item.setApprovedQuantity(null);
            item.setUnitPurchasePrice(decisionItem.getUnitPurchasePrice());
            item.setReason(decisionItem.getRiskReason());
            item.setCalcSnapshot(decisionItem.getCalcSnapshot());
            replenishmentItemMapper.insert(item);
            items.add(item);
        }

        applyTotals(plan, items);
        replenishmentPlanMapper.updateById(plan);
        return getPlanDetail(plan.getId());
    }

    @Transactional
    public ReplenishmentPlanDetailResponse updateDraft(
            Long planId,
            UpdateReplenishmentPlanRequest request,
            LoginUser loginUser
    ) {
        ReplenishmentPlan plan = requirePlan(planId);
        rules.requireDraft(plan.getStatus());
        rules.requireOwner(plan.getCreatedBy(), loginUser.getUserId());
        ensureNoDuplicateProducts(request.items());

        replenishmentItemMapper.delete(
                new LambdaQueryWrapper<ReplenishmentItem>()
                        .eq(ReplenishmentItem::getPlanId, planId)
        );

        List<ReplenishmentItem> items = buildPlanItems(
                planId,
                plan.getStoreId(),
                request.items()
        );

        items.forEach(replenishmentItemMapper::insert);

        plan.setRemark(normalizeText(request.remark()));
        applyTotals(plan, items);
        replenishmentPlanMapper.updateById(plan);

        return getPlanDetail(planId);
    }

    @Transactional
    public void deleteDraft(Long planId, LoginUser loginUser) {
        ReplenishmentPlan plan = requirePlan(planId);
        rules.requireDraft(plan.getStatus());
        rules.requireOwner(plan.getCreatedBy(), loginUser.getUserId());

        int affected = replenishmentPlanMapper.deleteById(planId);
        if (affected != 1) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "删除补货草稿失败，请刷新后重试"
            );
        }
    }

    @Transactional
    public ReplenishmentPlanDetailResponse submitPlan(
            Long planId,
            LoginUser loginUser
    ) {
        ReplenishmentPlan plan = requirePlan(planId);
        rules.requireDraft(plan.getStatus());
        rules.requireOwner(plan.getCreatedBy(), loginUser.getUserId());

        long itemCount = replenishmentItemMapper.selectCount(
                new LambdaQueryWrapper<ReplenishmentItem>()
                        .eq(ReplenishmentItem::getPlanId, planId)
        );

        if (itemCount == 0) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "补货计划没有明细，不能提交审批"
            );
        }

        int affected = replenishmentPlanMapper.submitIfDraft(
                planId,
                LocalDateTime.now()
        );

        if (affected != 1) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "计划状态已变化，请刷新后重试"
            );
        }

        insertApprovalRecord(
                planId,
                loginUser.getUserId(),
                ApprovalActionType.SUBMIT,
                "提交采购审批"
        );
        businessEventPublisher.publishPlanSubmitted(plan);

        return getPlanDetail(planId);
    }

    @Transactional
    public ReplenishmentPlanDetailResponse approvePlan(
            Long planId,
            ApprovalDecisionRequest request,
            LoginUser loginUser
    ) {
        ReplenishmentPlan plan = requirePlan(planId);
        rules.requirePending(plan.getStatus());

        int affected = replenishmentPlanMapper.completeIfPending(
                planId,
                ReplenishmentPlanStatus.APPROVED.name(),
                LocalDateTime.now()
        );

        if (affected != 1) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "该计划已被其他采购人员处理，请刷新后重试"
            );
        }

        replenishmentItemMapper.approveAllByPlanId(planId);

        insertApprovalRecord(
                planId,
                loginUser.getUserId(),
                ApprovalActionType.APPROVE,
                request.opinion().trim()
        );
        businessEventPublisher.publishPlanApproved(plan);

        return getPlanDetail(planId);
    }

    @Transactional
    public ReplenishmentPlanDetailResponse rejectPlan(
            Long planId,
            ApprovalDecisionRequest request,
            LoginUser loginUser
    ) {
        ReplenishmentPlan plan = requirePlan(planId);
        rules.requirePending(plan.getStatus());

        int affected = replenishmentPlanMapper.completeIfPending(
                planId,
                ReplenishmentPlanStatus.REJECTED.name(),
                LocalDateTime.now()
        );

        if (affected != 1) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "该计划已被其他采购人员处理，请刷新后重试"
            );
        }

        replenishmentItemMapper.rejectAllByPlanId(planId);

        insertApprovalRecord(
                planId,
                loginUser.getUserId(),
                ApprovalActionType.REJECT,
                request.opinion().trim()
        );
        businessEventPublisher.publishPlanRejected(plan);

        return getPlanDetail(planId);
    }

    private List<ReplenishmentItem> buildPlanItems(
            Long planId,
            Long storeId,
            List<ReplenishmentItemRequest> requests
    ) {
        List<ReplenishmentItem> items = new ArrayList<>();

        for (ReplenishmentItemRequest request : requests) {
            Product product = productMapper.selectById(request.productId());
            if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
                throw new BusinessException(
                        ResultCode.BAD_REQUEST,
                        "商品ID " + request.productId() + " 不存在或已停用"
                );
            }

            InventoryRiskDetailResponse riskDetail =
                    inventoryRiskService.getRiskDetail(storeId, request.productId());

            InventoryRiskItemResponse riskItem = riskDetail.item();
            int suggestedQuantity = riskItem.getFinalReplenishmentQuantity();

            if (suggestedQuantity <= 0) {
                throw new BusinessException(
                        ResultCode.BAD_REQUEST,
                        product.getProductName() + " 当前没有可执行的补货建议"
                );
            }

            rules.validateRequestedQuantity(
                    request.requestedQuantity(),
                    riskItem.getMinOrderQty(),
                    riskItem.getPackSize()
            );

            ReplenishmentItem item = new ReplenishmentItem();
            item.setPlanId(planId);
            item.setProductId(product.getId());
            item.setSupplierId(riskItem.getSupplierId());
            item.setSuggestedQuantity(suggestedQuantity);
            item.setRequestedQuantity(request.requestedQuantity());
            item.setApprovedQuantity(null);
            item.setUnitPurchasePrice(riskItem.getPurchasePrice());
            item.setReason(resolveItemReason(request.reason(), riskDetail.riskReason()));
            item.setCalcSnapshot(buildCalculationSnapshot(riskDetail));

            items.add(item);
        }

        return items;
    }

    private void applyTotals(
            ReplenishmentPlan plan,
            List<ReplenishmentItem> items
    ) {
        int totalQuantity = items.stream()
                .map(ReplenishmentItem::getRequestedQuantity)
                .mapToInt(Integer::intValue)
                .sum();

        BigDecimal estimatedAmount = items.stream()
                .map(item -> item.getUnitPurchasePrice()
                        .multiply(BigDecimal.valueOf(item.getRequestedQuantity())))
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        plan.setTotalItems(items.size());
        plan.setTotalQuantity(totalQuantity);
        plan.setEstimatedAmount(estimatedAmount);
    }

    private void insertApprovalRecord(
            Long planId,
            Long operatorId,
            ApprovalActionType actionType,
            String opinion
    ) {
        ApprovalRecord record = new ApprovalRecord();
        record.setPlanId(planId);
        record.setOperatorId(operatorId);
        record.setActionType(actionType.name());
        record.setOpinion(opinion);
        approvalRecordMapper.insert(record);
    }

    private ReplenishmentPlan requirePlan(Long planId) {
        ReplenishmentPlan plan = replenishmentPlanMapper.selectById(planId);
        if (plan == null) {
            throw new BusinessException(
                    ResultCode.NOT_FOUND,
                    "补货计划不存在"
            );
        }
        return plan;
    }

    private Store requireEnabledStore(Long storeId) {
        Store store = storeMapper.selectById(storeId);
        if (store == null || !Boolean.TRUE.equals(store.getEnabled())) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "门店不存在或已停用"
            );
        }
        return store;
    }

    private void ensureNoDuplicateProducts(
            List<ReplenishmentItemRequest> items
    ) {
        Set<Long> productIds = new HashSet<>();
        for (ReplenishmentItemRequest item : items) {
            if (!productIds.add(item.productId())) {
                throw new BusinessException(
                        ResultCode.BAD_REQUEST,
                        "同一补货计划中不能重复添加商品ID " + item.productId()
                );
            }
        }
    }

    private String buildCalculationSnapshot(
            InventoryRiskDetailResponse detail
    ) {
        InventoryRiskItemResponse item = detail.item();

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("analysisDays", detail.analysisDays());
        snapshot.put("startDate", detail.startDate());
        snapshot.put("endDate", detail.endDate());
        snapshot.put("storeId", item.getStoreId());
        snapshot.put("productId", item.getProductId());
        snapshot.put("riskLevel", item.getRiskLevel().name());
        snapshot.put("riskType", item.getRiskType().name());
        snapshot.put("severity", item.getSeverity().name());
        snapshot.put("availableQuantity", item.getAvailableQuantity());
        snapshot.put("salesLast7Days", item.getSalesLast7Days());
        snapshot.put("salesLast14Days", item.getSalesLast14Days());
        snapshot.put("salesLast30Days", item.getSalesLast30Days());
        snapshot.put("averageDailySales", item.getAverageDailySales());
        snapshot.put("forecastMethod", item.getForecastMethod().name());
        snapshot.put("forecastHorizonDays", item.getForecastHorizonDays());
        snapshot.put("forecastDemand", item.getForecastDemand());
        snapshot.put("expectedStockAtHorizon", item.getExpectedStockAtHorizon());
        snapshot.put("sellableDays", item.getSellableDays());
        snapshot.put("leadTimeDays", item.getLeadTimeDays());
        snapshot.put("safetyStockDays", item.getSafetyStockDays());
        snapshot.put("packSize", item.getPackSize());
        snapshot.put("minOrderQty", item.getMinOrderQty());
        snapshot.put("rawReplenishmentQuantity", item.getRawReplenishmentQuantity());
        snapshot.put("finalReplenishmentQuantity", item.getFinalReplenishmentQuantity());
        snapshot.put("capturedAt", LocalDateTime.now());

        try {
            return objectMapper.writeValueAsString(snapshot);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ResultCode.INTERNAL_SERVER_ERROR,
                    "补货计算快照生成失败"
            );
        }
    }

    private String resolveItemReason(
            String requestedReason,
            String calculatedReason
    ) {
        String normalized = normalizeText(requestedReason);
        return normalized == null ? calculatedReason : normalized;
    }

    private String buildDecisionPlanRemark(DecisionScheme scheme) {
        String base = "由智能决策方案 " + scheme.getSchemeNo() + " 批量转换";
        String schemeRemark = normalizeText(scheme.getRemark());
        String remark = schemeRemark == null ? base : base + "；" + schemeRemark;
        return remark.length() <= 500 ? remark : remark.substring(0, 500);
    }

    private String generatePlanNo() {
        String timePart = LocalDateTime.now().format(PLAN_NO_TIME_FORMAT);
        String randomPart = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 6)
                .toUpperCase(Locale.ROOT);
        return "RP-" + timePart + "-" + randomPart;
    }

    private void enrichPlanNames(ReplenishmentPlanListItemResponse item) {
        try {
            item.setStatusName(
                    ReplenishmentPlanStatus.valueOf(item.getStatus()).getDisplayName()
            );
        } catch (RuntimeException exception) {
            item.setStatusName(item.getStatus());
        }

        try {
            item.setSourceTypeName(
                    ReplenishmentSourceType.valueOf(item.getSourceType()).getDisplayName()
            );
        } catch (RuntimeException exception) {
            item.setSourceTypeName(item.getSourceType());
        }
    }

    private void enrichApprovalActionName(ApprovalRecordResponse record) {
        try {
            record.setActionName(
                    ApprovalActionType.valueOf(record.getActionType()).getDisplayName()
            );
        } catch (RuntimeException exception) {
            record.setActionName(record.getActionType());
        }
    }

    private String normalizeStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }

        try {
            return ReplenishmentPlanStatus.valueOf(
                    status.trim().toUpperCase(Locale.ROOT)
            ).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "status仅支持 DRAFT、PENDING、APPROVED、REJECTED、CANCELLED"
            );
        }
    }

    private String normalizeSourceType(String sourceType) {
        if (!StringUtils.hasText(sourceType)) {
            return null;
        }

        try {
            return ReplenishmentSourceType.valueOf(
                    sourceType.trim().toUpperCase(Locale.ROOT)
            ).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "sourceType仅支持 MANUAL、DECISION、AGENT"
            );
        }
    }

    private void validateDateRange(ReplenishmentPlanQuery query) {
        if (query.getStartDate() != null
                && query.getEndDate() != null
                && query.getStartDate().isAfter(query.getEndDate())) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "开始日期不能晚于结束日期"
            );
        }
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }
}
