package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.DecisionAllocationStatus;
import com.retailmind.server.common.enums.DecisionFulfillmentType;
import com.retailmind.server.common.enums.DecisionSchemeStatus;
import com.retailmind.server.common.enums.DemandForecastMethod;
import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.decision.DecisionAllocationResult;
import com.retailmind.server.domain.decision.DecisionBudgetAllocation;
import com.retailmind.server.domain.decision.DecisionBudgetAllocator;
import com.retailmind.server.domain.decision.DecisionCandidate;
import com.retailmind.server.domain.decision.DecisionSchemeRules;
import com.retailmind.server.domain.transfer.TransferAllocation;
import com.retailmind.server.domain.transfer.TransferSuggestionPlan;
import com.retailmind.server.dto.decision.DecisionExecutionDraftResponse;
import com.retailmind.server.dto.decision.DecisionSchemeDetailResponse;
import com.retailmind.server.dto.decision.DecisionTransferAllocationResponse;
import com.retailmind.server.dto.decision.DecisionSchemeItemResponse;
import com.retailmind.server.dto.decision.DecisionSchemeListItemResponse;
import com.retailmind.server.dto.decision.DecisionSchemeQuery;
import com.retailmind.server.dto.decision.GenerateDecisionSchemeRequest;
import com.retailmind.server.dto.decision.UpdateDecisionSchemeItemRequest;
import com.retailmind.server.dto.inventory.InventoryRiskItemResponse;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanDetailResponse;
import com.retailmind.server.dto.transfer.TransferOrderDetailResponse;
import com.retailmind.server.entity.DecisionScheme;
import com.retailmind.server.entity.DecisionSchemeItem;
import com.retailmind.server.entity.DecisionTransferAllocation;
import com.retailmind.server.entity.ProductCategory;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.DecisionSchemeItemMapper;
import com.retailmind.server.mapper.DecisionSchemeMapper;
import com.retailmind.server.mapper.DecisionTransferAllocationMapper;
import com.retailmind.server.mapper.ProductCategoryMapper;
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
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.HashMap;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class DecisionSchemeService {

    private static final DateTimeFormatter SCHEME_NO_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmssSSS");
    private static final DemandForecastMethod DEFAULT_FORECAST_METHOD =
            DemandForecastMethod.MOVING_AVERAGE;
    private static final int DEFAULT_FORECAST_HORIZON_DAYS = 7;
    private static final String PURCHASE_ONLY_MODE = "PURCHASE_ONLY";
    private static final String TRANSFER_FIRST_MODE = "TRANSFER_FIRST_PURCHASE_FALLBACK";
    private static final List<String> BUDGET_RULES = List.of(
            "方案目标库存天数=max(预测周期, 交货周期+安全库存天数)，7天方案必须覆盖完整7天预测需求",
            "STOCKOUT优先于LOW_STOCK",
            "同类风险中HIGH优先于MEDIUM、LOW",
            "可售天数越短越优先",
            "预测日均销量越高越优先",
            "数量必须满足最小起订量和整箱规则",
            "所有采购分配商品总金额不得超过预算上限",
            "preferTransfer=true时先使用安全可调拨库存，剩余缺口再进入采购预算"
    );

    private final DecisionSchemeMapper decisionSchemeMapper;
    private final DecisionSchemeItemMapper decisionSchemeItemMapper;
    private final DecisionTransferAllocationMapper decisionTransferAllocationMapper;
    private final StoreMapper storeMapper;
    private final ProductCategoryMapper productCategoryMapper;
    private final InventoryRiskService inventoryRiskService;
    private final DecisionBudgetAllocator decisionBudgetAllocator;
    private final DecisionSchemeRules decisionSchemeRules;
    private final ReplenishmentPlanService replenishmentPlanService;
    private final TransferSuggestionService transferSuggestionService;
    private final TransferOrderService transferOrderService;
    private final ObjectMapper objectMapper;

    public PageResponse<DecisionSchemeListItemResponse> querySchemes(
            DecisionSchemeQuery query,
            LoginUser loginUser
    ) {
        validateDateRange(query);
        String status = normalizeStatus(query.getStatus());
        Long createdBy = "OPERATOR".equals(loginUser.getRoleCode())
                ? loginUser.getUserId()
                : query.getCreatedBy();

        Page<DecisionSchemeListItemResponse> page =
                new Page<>(query.getPage(), query.getSize());
        IPage<DecisionSchemeListItemResponse> result =
                decisionSchemeMapper.selectSchemePage(
                        page,
                        normalizeText(query.getKeyword()),
                        query.getStoreId(),
                        createdBy,
                        status,
                        query.getStartDate(),
                        query.getEndDate()
                );
        result.getRecords().forEach(this::enrichSchemeHeader);

        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    public DecisionSchemeDetailResponse getSchemeDetail(
            Long schemeId,
            LoginUser loginUser
    ) {
        DecisionSchemeDetailResponse detail = loadSchemeDetail(schemeId);
        if ("OPERATOR".equals(loginUser.getRoleCode())
                && !detail.scheme().getCreatedBy().equals(loginUser.getUserId())) {
            throw new BusinessException(
                    ResultCode.FORBIDDEN,
                    "只能查看自己创建的决策方案"
            );
        }
        return detail;
    }

    private DecisionSchemeDetailResponse loadSchemeDetail(Long schemeId) {
        DecisionSchemeListItemResponse header =
                decisionSchemeMapper.selectSchemeHeader(schemeId);
        if (header == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "决策方案不存在");
        }
        enrichSchemeHeader(header);

        List<DecisionSchemeItemResponse> items =
                decisionSchemeItemMapper.selectSchemeItems(schemeId);
        Map<Long, List<DecisionTransferAllocationResponse>> transferByItemId =
                decisionTransferAllocationMapper.selectBySchemeId(schemeId).stream()
                        .peek(this::enrichTransferAllocation)
                        .collect(Collectors.groupingBy(
                                DecisionTransferAllocationResponse::getDecisionItemId,
                                LinkedHashMap::new,
                                Collectors.toList()
                        ));
        items.forEach(item -> {
            enrichSchemeItem(item);
            item.setTransferAllocations(
                    transferByItemId.getOrDefault(item.getId(), List.of())
            );
        });
        List<DecisionSchemeItemResponse> unmetItems = items.stream()
                .filter(item -> item.getUnmetQuantity() != null
                        && item.getUnmetQuantity() > 0)
                .toList();

        return new DecisionSchemeDetailResponse(
                header,
                items,
                unmetItems,
                BUDGET_RULES
        );
    }

    @Transactional
    public DecisionSchemeDetailResponse generateScheme(
            GenerateDecisionSchemeRequest request,
            LoginUser loginUser
    ) {
        Store store = requireEnabledStore(request.storeId());
        ProductCategory category = requireEnabledCategory(request.categoryId());
        InventoryRiskType riskType = parseRiskType(request.riskType());
        int horizonDays = resolveHorizonDays(request.forecastHorizonDays());
        DemandForecastMethod forecastMethod = parseForecastMethod(request.forecastMethod());
        boolean preferTransfer = Boolean.TRUE.equals(request.preferTransfer());
        boolean onlyHighRisk = Boolean.TRUE.equals(request.onlyHighRisk());
        BigDecimal budgetLimit = money(request.budgetLimit());
        decisionSchemeRules.validateBudget(budgetLimit);

        DecisionScheme scheme = new DecisionScheme();
        scheme.setSchemeNo(generateSchemeNo());
        scheme.setStoreId(store.getId());
        scheme.setCategoryId(category == null ? null : category.getId());
        scheme.setRiskType(riskType == null ? null : riskType.name());
        scheme.setOnlyHighRisk(onlyHighRisk);
        scheme.setForecastHorizonDays(horizonDays);
        scheme.setForecastMethod(forecastMethod.name());
        scheme.setBudgetLimit(budgetLimit);
        scheme.setPreferTransfer(preferTransfer);
        scheme.setFulfillmentMode(preferTransfer ? TRANSFER_FIRST_MODE : PURCHASE_ONLY_MODE);
        scheme.setStatus(DecisionSchemeStatus.DRAFT.name());
        scheme.setCreatedBy(loginUser.getUserId());
        scheme.setRemark(normalizeText(request.remark()));
        scheme.setDecisionNote(buildDecisionNote(preferTransfer));
        initializeTotals(scheme);

        decisionSchemeMapper.insert(scheme);
        regenerateItems(scheme, riskType, forecastMethod);
        decisionSchemeMapper.updateById(scheme);

        return loadSchemeDetail(scheme.getId());
    }

    @Transactional
    public DecisionSchemeDetailResponse updateItem(
            Long schemeId,
            Long itemId,
            UpdateDecisionSchemeItemRequest request,
            LoginUser loginUser
    ) {
        DecisionScheme scheme = requireSchemeForUpdate(schemeId);
        decisionSchemeRules.requireDraft(scheme.getStatus());
        decisionSchemeRules.requireOwner(scheme.getCreatedBy(), loginUser.getUserId());

        DecisionSchemeItem item = decisionSchemeItemMapper.selectById(itemId);
        if (item == null || !schemeId.equals(item.getSchemeId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "决策方案明细不存在");
        }

        int allocatedQuantity = request.allocatedQuantity();
        int transferQuantity = valueOrZero(item.getTransferQuantity());
        if (allocatedQuantity < transferQuantity) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "人工调整总数量不能低于已生成的调拨数量" + transferQuantity
            );
        }
        int purchaseQuantity = allocatedQuantity - transferQuantity;
        int maxPurchaseQuantity = Math.max(
                0,
                valueOrZero(item.getSuggestedQuantity()) - transferQuantity
        );
        decisionSchemeRules.validateAllocatedQuantity(
                purchaseQuantity,
                maxPurchaseQuantity,
                item.getMinOrderQty(),
                item.getPackSize()
        );

        BigDecimal newAmount = money(item.getUnitPurchasePrice())
                .multiply(BigDecimal.valueOf(purchaseQuantity))
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal amountWithoutCurrentItem = money(scheme.getAllocatedAmount())
                .subtract(money(item.getAllocatedAmount()));
        BigDecimal newTotalAmount = amountWithoutCurrentItem.add(newAmount);
        if (newTotalAmount.compareTo(money(scheme.getBudgetLimit())) > 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "调整后方案金额将超过预算上限"
            );
        }

        int previousAllocatedQuantity = valueOrZero(item.getAllocatedQuantity());
        String adjustmentReason = normalizeText(request.reason());
        item.setAllocatedQuantity(allocatedQuantity);
        item.setPurchaseQuantity(purchaseQuantity);
        item.setUnmetQuantity(Math.max(0, item.getSuggestedQuantity() - allocatedQuantity));
        item.setAllocatedAmount(newAmount);
        item.setAllocationStatus(resolveAllocationStatus(
                item.getSuggestedQuantity(),
                allocatedQuantity
        ).name());
        item.setFulfillmentType(resolveFulfillmentType(
                transferQuantity,
                purchaseQuantity
        ).name());
        item.setAllocationReason(resolveManualAdjustmentReason(
                adjustmentReason,
                allocatedQuantity,
                item.getSuggestedQuantity()
        ));
        item.setCalcSnapshot(updateItemSnapshotForManualAdjustment(
                item,
                previousAllocatedQuantity,
                adjustmentReason,
                loginUser.getUserId()
        ));
        decisionSchemeItemMapper.updateById(item);

        refreshSchemeTotals(scheme);
        return loadSchemeDetail(schemeId);
    }

    @Transactional
    public DecisionSchemeDetailResponse deleteItem(
            Long schemeId,
            Long itemId,
            LoginUser loginUser
    ) {
        DecisionScheme scheme = requireSchemeForUpdate(schemeId);
        decisionSchemeRules.requireDraft(scheme.getStatus());
        decisionSchemeRules.requireOwner(scheme.getCreatedBy(), loginUser.getUserId());

        DecisionSchemeItem item = decisionSchemeItemMapper.selectById(itemId);
        if (item == null || !schemeId.equals(item.getSchemeId())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "决策方案明细不存在");
        }
        decisionTransferAllocationMapper.delete(
                new LambdaQueryWrapper<DecisionTransferAllocation>()
                        .eq(DecisionTransferAllocation::getDecisionItemId, itemId)
        );
        decisionSchemeItemMapper.deleteById(itemId);
        refreshSchemeTotals(scheme);
        return loadSchemeDetail(schemeId);
    }

    @Transactional
    public DecisionSchemeDetailResponse recalculate(
            Long schemeId,
            LoginUser loginUser
    ) {
        DecisionScheme scheme = requireSchemeForUpdate(schemeId);
        decisionSchemeRules.requireDraft(scheme.getStatus());
        decisionSchemeRules.requireOwner(scheme.getCreatedBy(), loginUser.getUserId());

        decisionTransferAllocationMapper.delete(
                new LambdaQueryWrapper<DecisionTransferAllocation>()
                        .eq(DecisionTransferAllocation::getSchemeId, schemeId)
        );
        decisionSchemeItemMapper.delete(
                new LambdaQueryWrapper<DecisionSchemeItem>()
                        .eq(DecisionSchemeItem::getSchemeId, schemeId)
        );
        InventoryRiskType riskType = parseStoredRiskType(scheme.getRiskType());
        DemandForecastMethod forecastMethod =
                parseForecastMethod(scheme.getForecastMethod());
        regenerateItems(scheme, riskType, forecastMethod);
        decisionSchemeMapper.updateById(scheme);
        return loadSchemeDetail(schemeId);
    }

    @Transactional
    public void deleteScheme(Long schemeId, LoginUser loginUser) {
        DecisionScheme scheme = requireSchemeForUpdate(schemeId);
        decisionSchemeRules.requireDraft(scheme.getStatus());
        decisionSchemeRules.requireOwner(scheme.getCreatedBy(), loginUser.getUserId());

        decisionTransferAllocationMapper.delete(
                new LambdaQueryWrapper<DecisionTransferAllocation>()
                        .eq(DecisionTransferAllocation::getSchemeId, schemeId)
        );
        decisionSchemeItemMapper.delete(
                new LambdaQueryWrapper<DecisionSchemeItem>()
                        .eq(DecisionSchemeItem::getSchemeId, schemeId)
        );
        int affected = decisionSchemeMapper.deleteById(schemeId);
        if (affected != 1) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "删除决策方案失败，请刷新后重试"
            );
        }
    }

    @Transactional
    public ReplenishmentPlanDetailResponse convertToReplenishmentDraft(
            Long schemeId,
            LoginUser loginUser
    ) {
        DecisionScheme scheme = requireSchemeForUpdate(schemeId);
        decisionSchemeRules.requireOwner(scheme.getCreatedBy(), loginUser.getUserId());

        if (DecisionSchemeStatus.CONVERTED.name().equals(scheme.getStatus())) {
            if (valueOrZero(scheme.getConvertedTransferOrderCount()) > 0) {
                throw new BusinessException(
                        ResultCode.BAD_REQUEST,
                        "该方案包含调拨执行草稿，请使用convert-to-execution-drafts查看完整结果"
                );
            }
            if (scheme.getConvertedPlanId() == null) {
                throw new BusinessException(
                        ResultCode.BUSINESS_ERROR,
                        "该方案只生成了调拨草稿，没有补货草稿"
                );
            }
            return replenishmentPlanService.getPlanDetail(scheme.getConvertedPlanId());
        }
        decisionSchemeRules.requireDraft(scheme.getStatus());

        List<DecisionSchemeItem> allItems = decisionSchemeItemMapper.selectList(
                new LambdaQueryWrapper<DecisionSchemeItem>()
                        .eq(DecisionSchemeItem::getSchemeId, schemeId)
                        .orderByAsc(DecisionSchemeItem::getPriorityRank)
        );
        boolean hasTransfer = allItems.stream()
                .anyMatch(item -> valueOrZero(item.getTransferQuantity()) > 0);
        if (hasTransfer) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "该方案包含门店调拨，请使用convert-to-execution-drafts生成完整执行草稿"
            );
        }
        List<DecisionSchemeItem> purchaseItems = allItems.stream()
                .filter(item -> resolvePurchaseQuantity(item) > 0)
                .toList();
        if (purchaseItems.isEmpty()) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "方案没有采购数量，不能转换为补货草稿"
            );
        }

        ReplenishmentPlanDetailResponse plan =
                replenishmentPlanService.createPlanFromDecisionScheme(
                        scheme,
                        purchaseItems,
                        loginUser
                );
        int affected = decisionSchemeMapper.markConvertedIfDraft(
                schemeId,
                plan.plan().getId(),
                0,
                LocalDateTime.now()
        );
        if (affected != 1) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "方案状态已变化，请刷新后重试"
            );
        }
        return plan;
    }

    @Transactional
    public DecisionExecutionDraftResponse convertToExecutionDrafts(
            Long schemeId,
            LoginUser loginUser
    ) {
        DecisionScheme scheme = requireSchemeForUpdate(schemeId);
        decisionSchemeRules.requireOwner(scheme.getCreatedBy(), loginUser.getUserId());

        if (DecisionSchemeStatus.CONVERTED.name().equals(scheme.getStatus())) {
            ReplenishmentPlanDetailResponse existingPlan = scheme.getConvertedPlanId() == null
                    ? null
                    : replenishmentPlanService.getPlanDetail(scheme.getConvertedPlanId());
            List<TransferOrderDetailResponse> existingTransfers =
                    transferOrderService.listByDecisionScheme(schemeId, loginUser);
            return buildExecutionResponse(scheme, existingPlan, existingTransfers);
        }
        decisionSchemeRules.requireDraft(scheme.getStatus());

        List<DecisionSchemeItem> allItems = decisionSchemeItemMapper.selectList(
                new LambdaQueryWrapper<DecisionSchemeItem>()
                        .eq(DecisionSchemeItem::getSchemeId, schemeId)
                        .orderByAsc(DecisionSchemeItem::getPriorityRank)
        );
        List<DecisionSchemeItem> purchaseItems = allItems.stream()
                .filter(item -> resolvePurchaseQuantity(item) > 0)
                .toList();
        List<DecisionTransferAllocation> transferAllocations =
                decisionTransferAllocationMapper.selectList(
                        new LambdaQueryWrapper<DecisionTransferAllocation>()
                                .eq(DecisionTransferAllocation::getSchemeId, schemeId)
                                .gt(DecisionTransferAllocation::getAllocatedQuantity, 0)
                                .orderByAsc(DecisionTransferAllocation::getSourceStoreId)
                                .orderByAsc(DecisionTransferAllocation::getId)
                );
        if (purchaseItems.isEmpty() && transferAllocations.isEmpty()) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "方案没有可执行的采购或调拨数量"
            );
        }

        ReplenishmentPlanDetailResponse plan = purchaseItems.isEmpty()
                ? null
                : replenishmentPlanService.createPlanFromDecisionScheme(
                        scheme,
                        purchaseItems,
                        loginUser
                );
        List<TransferOrderDetailResponse> transferOrders =
                transferOrderService.createDraftsFromDecisionAllocations(
                        scheme,
                        transferAllocations,
                        loginUser
                );

        int affected = decisionSchemeMapper.markConvertedIfDraft(
                schemeId,
                plan == null ? null : plan.plan().getId(),
                transferOrders.size(),
                LocalDateTime.now()
        );
        if (affected != 1) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "方案状态已变化，请刷新后重试"
            );
        }
        scheme.setStatus(DecisionSchemeStatus.CONVERTED.name());
        scheme.setConvertedPlanId(plan == null ? null : plan.plan().getId());
        scheme.setConvertedTransferOrderCount(transferOrders.size());
        return buildExecutionResponse(scheme, plan, transferOrders);
    }

    private DecisionExecutionDraftResponse buildExecutionResponse(
            DecisionScheme scheme,
            ReplenishmentPlanDetailResponse plan,
            List<TransferOrderDetailResponse> transferOrders
    ) {
        int purchaseItemCount = plan == null ? 0 : plan.items().size();
        int transferItemCount = transferOrders.stream()
                .mapToInt(order -> order.items().size())
                .sum();
        return new DecisionExecutionDraftResponse(
                scheme.getId(),
                scheme.getSchemeNo(),
                plan,
                transferOrders,
                purchaseItemCount,
                transferOrders.size(),
                transferItemCount,
                "已按调拨优先、采购兜底生成执行草稿；调拨单和补货计划仍需分别提交审批"
        );
    }

    private void regenerateItems(
            DecisionScheme scheme,
            InventoryRiskType riskType,
            DemandForecastMethod forecastMethod
    ) {
        List<InventoryRiskItemResponse> risks =
                inventoryRiskService.listDecisionCandidates(
                        scheme.getStoreId(),
                        scheme.getCategoryId(),
                        riskType,
                        Boolean.TRUE.equals(scheme.getOnlyHighRisk()),
                        scheme.getForecastHorizonDays(),
                        forecastMethod
                );
        if (risks.isEmpty()) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "没有找到符合条件且需要补货的风险商品"
            );
        }

        Map<Long, InventoryRiskItemResponse> riskByProductId = risks.stream()
                .collect(Collectors.toMap(
                        InventoryRiskItemResponse::getProductId,
                        Function.identity(),
                        (left, right) -> left,
                        LinkedHashMap::new
                ));
        List<InventoryRiskItemResponse> uniqueRisks =
                new ArrayList<>(riskByProductId.values());
        Map<Long, TransferSuggestionPlan> transferPlans = new LinkedHashMap<>();
        List<DecisionCandidate> purchaseCandidates = new ArrayList<>();

        for (InventoryRiskItemResponse risk : uniqueRisks) {
            int suggestedQuantity = risk.getFinalReplenishmentQuantity();
            TransferSuggestionPlan transferPlan = Boolean.TRUE.equals(scheme.getPreferTransfer())
                    ? transferSuggestionService.suggestPlan(
                            scheme.getStoreId(),
                            risk.getProductId(),
                            suggestedQuantity,
                            scheme.getForecastHorizonDays(),
                            forecastMethod
                    )
                    : new TransferSuggestionPlan(
                            suggestedQuantity,
                            0,
                            0,
                            suggestedQuantity,
                            List.of()
                    );
            transferPlans.put(risk.getProductId(), transferPlan);
            int purchaseNeed = Math.max(0, suggestedQuantity - transferPlan.allocatedQuantity());
            purchaseCandidates.add(toCandidate(risk, purchaseNeed));
        }

        DecisionBudgetAllocation purchaseAllocation =
                decisionBudgetAllocator.allocate(purchaseCandidates, scheme.getBudgetLimit());
        List<DecisionSchemeItem> persistedItems = new ArrayList<>();

        for (DecisionAllocationResult result : purchaseAllocation.results()) {
            InventoryRiskItemResponse risk =
                    riskByProductId.get(result.candidate().productId());
            TransferSuggestionPlan transferPlan =
                    transferPlans.get(result.candidate().productId());
            DecisionSchemeItem item = buildSchemeItem(
                    scheme.getId(),
                    risk,
                    transferPlan,
                    result
            );
            decisionSchemeItemMapper.insert(item);
            persistTransferAllocations(scheme, item, transferPlan);
            persistedItems.add(item);
        }

        applyHybridTotals(scheme, persistedItems);
        scheme.setGenerationSnapshot(buildGenerationSnapshot(
                scheme,
                uniqueRisks,
                purchaseAllocation,
                transferPlans
        ));
    }

    private DecisionSchemeItem buildSchemeItem(
            Long schemeId,
            InventoryRiskItemResponse risk,
            TransferSuggestionPlan transferPlan,
            DecisionAllocationResult purchaseResult
    ) {
        int suggestedQuantity = risk.getFinalReplenishmentQuantity();
        int transferQuantity = transferPlan.allocatedQuantity();
        int purchaseQuantity = purchaseResult.allocatedQuantity();
        int allocatedQuantity = transferQuantity + purchaseQuantity;
        int unmetQuantity = Math.max(0, suggestedQuantity - allocatedQuantity);
        BigDecimal unitPrice = money(risk.getPurchasePrice());

        DecisionSchemeItem item = new DecisionSchemeItem();
        item.setSchemeId(schemeId);
        item.setProductId(risk.getProductId());
        item.setSupplierId(risk.getSupplierId());
        item.setPriorityRank(purchaseResult.priorityRank());
        item.setRiskType(risk.getRiskType().name());
        item.setSeverity(risk.getSeverity().name());
        item.setSellableDays(risk.getSellableDays());
        item.setForecastDailyAverage(risk.getForecastDailyAverage());
        item.setForecastDemand(risk.getForecastDemand());
        item.setAvailableQuantity(risk.getAvailableQuantity());
        item.setSuggestedQuantity(suggestedQuantity);
        item.setAllocatedQuantity(allocatedQuantity);
        item.setTransferQuantity(transferQuantity);
        item.setPurchaseQuantity(purchaseQuantity);
        item.setSourceStoreCount(transferPlan.allocations().size());
        item.setUnmetQuantity(unmetQuantity);
        item.setPackSize(risk.getPackSize());
        item.setMinOrderQty(risk.getMinOrderQty());
        item.setUnitPurchasePrice(unitPrice);
        item.setSuggestedAmount(unitPrice
                .multiply(BigDecimal.valueOf(suggestedQuantity))
                .setScale(2, RoundingMode.HALF_UP));
        item.setAllocatedAmount(unitPrice
                .multiply(BigDecimal.valueOf(purchaseQuantity))
                .setScale(2, RoundingMode.HALF_UP));
        item.setAllocationStatus(resolveAllocationStatus(
                suggestedQuantity,
                allocatedQuantity
        ).name());
        item.setFulfillmentType(resolveFulfillmentType(
                transferQuantity,
                purchaseQuantity
        ).name());
        item.setRiskReason(risk.getRiskReason());
        item.setPriorityReason(purchaseResult.priorityReason());
        item.setAllocationReason(buildHybridAllocationReason(
                transferQuantity,
                purchaseQuantity,
                unmetQuantity,
                purchaseResult.candidate().suggestedQuantity() > 0
                        ? purchaseResult.allocationReason()
                        : null
        ));
        item.setCalcSnapshot(buildItemSnapshot(
                risk,
                transferPlan,
                purchaseResult,
                suggestedQuantity
        ));
        return item;
    }

    private void persistTransferAllocations(
            DecisionScheme scheme,
            DecisionSchemeItem item,
            TransferSuggestionPlan transferPlan
    ) {
        for (TransferAllocation allocation : transferPlan.allocations()) {
            DecisionTransferAllocation entity = new DecisionTransferAllocation();
            entity.setSchemeId(scheme.getId());
            entity.setDecisionItemId(item.getId());
            entity.setProductId(item.getProductId());
            entity.setSourceStoreId(allocation.sourceStoreId());
            entity.setTargetStoreId(scheme.getStoreId());
            entity.setAllocatedQuantity(allocation.allocatedQuantity());
            entity.setPackSize(allocation.packSize());
            entity.setSourceRiskType(allocation.sourceRiskType().name());
            entity.setSourceCurrentQuantitySnapshot(allocation.currentQuantity());
            entity.setSourceReservedQuantitySnapshot(allocation.reservedQuantity());
            entity.setSourceProtectedQuantity(allocation.protectedQuantity());
            entity.setSourceTransferableQuantity(allocation.transferableQuantity());
            entity.setSameCity(allocation.sameCity());
            entity.setAllocationReason(allocation.allocationReason());
            Map<String, Object> allocationSnapshot = new LinkedHashMap<>();
            allocationSnapshot.put("sourceStoreId", allocation.sourceStoreId());
            allocationSnapshot.put("targetStoreId", scheme.getStoreId());
            allocationSnapshot.put("productId", item.getProductId());
            allocationSnapshot.put("allocatedQuantity", allocation.allocatedQuantity());
            allocationSnapshot.put("sourceRiskType", allocation.sourceRiskType().name());
            allocationSnapshot.put("sourceCurrentQuantity", allocation.currentQuantity());
            allocationSnapshot.put("sourceReservedQuantity", allocation.reservedQuantity());
            allocationSnapshot.put("sourceProtectedQuantity", allocation.protectedQuantity());
            allocationSnapshot.put("sourceTransferableQuantity", allocation.transferableQuantity());
            allocationSnapshot.put("sameCity", allocation.sameCity());
            allocationSnapshot.put("capturedAt", LocalDateTime.now().toString());
            entity.setCalcSnapshot(writeJson(allocationSnapshot, "调拨分配快照保存失败"));
            decisionTransferAllocationMapper.insert(entity);
        }
    }

    private DecisionCandidate toCandidate(
            InventoryRiskItemResponse risk,
            int purchaseNeed
    ) {
        return new DecisionCandidate(
                risk.getProductId(),
                risk.getRiskType(),
                risk.getSeverity(),
                risk.getSellableDays(),
                risk.getForecastDailyAverage(),
                purchaseNeed,
                risk.getPackSize(),
                risk.getMinOrderQty(),
                risk.getPurchasePrice()
        );
    }

    private void applyHybridTotals(
            DecisionScheme scheme,
            List<DecisionSchemeItem> items
    ) {
        int selectedItems = (int) items.stream()
                .filter(item -> valueOrZero(item.getAllocatedQuantity()) > 0)
                .count();
        int unmetItems = (int) items.stream()
                .filter(item -> valueOrZero(item.getUnmetQuantity()) > 0)
                .count();
        int totalSuggestedQuantity = items.stream()
                .mapToInt(item -> valueOrZero(item.getSuggestedQuantity()))
                .sum();
        int totalAllocatedQuantity = items.stream()
                .mapToInt(item -> valueOrZero(item.getAllocatedQuantity()))
                .sum();
        BigDecimal suggestedAmount = items.stream()
                .map(DecisionSchemeItem::getSuggestedAmount)
                .map(this::money)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal allocatedAmount = items.stream()
                .map(DecisionSchemeItem::getAllocatedAmount)
                .map(this::money)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        scheme.setTotalCandidates(items.size());
        scheme.setSelectedItems(selectedItems);
        scheme.setUnmetItems(unmetItems);
        scheme.setTotalSuggestedQuantity(totalSuggestedQuantity);
        scheme.setTotalAllocatedQuantity(totalAllocatedQuantity);
        scheme.setSuggestedAmount(suggestedAmount);
        scheme.setAllocatedAmount(allocatedAmount);
        scheme.setRemainingBudget(money(scheme.getBudgetLimit())
                .subtract(allocatedAmount)
                .max(BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP));
    }

    private void refreshSchemeTotals(DecisionScheme scheme) {
        List<DecisionSchemeItem> items = decisionSchemeItemMapper.selectList(
                new LambdaQueryWrapper<DecisionSchemeItem>()
                        .eq(DecisionSchemeItem::getSchemeId, scheme.getId())
        );

        int selectedItems = (int) items.stream()
                .filter(item -> valueOrZero(item.getAllocatedQuantity()) > 0)
                .count();
        int unmetItems = (int) items.stream()
                .filter(item -> valueOrZero(item.getUnmetQuantity()) > 0)
                .count();
        int totalSuggestedQuantity = items.stream()
                .mapToInt(item -> valueOrZero(item.getSuggestedQuantity()))
                .sum();
        int totalAllocatedQuantity = items.stream()
                .mapToInt(item -> valueOrZero(item.getAllocatedQuantity()))
                .sum();
        BigDecimal suggestedAmount = items.stream()
                .map(DecisionSchemeItem::getSuggestedAmount)
                .map(this::money)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        BigDecimal allocatedAmount = items.stream()
                .map(DecisionSchemeItem::getAllocatedAmount)
                .map(this::money)
                .reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);

        scheme.setTotalCandidates(items.size());
        scheme.setSelectedItems(selectedItems);
        scheme.setUnmetItems(unmetItems);
        scheme.setTotalSuggestedQuantity(totalSuggestedQuantity);
        scheme.setTotalAllocatedQuantity(totalAllocatedQuantity);
        scheme.setSuggestedAmount(suggestedAmount);
        scheme.setAllocatedAmount(allocatedAmount);
        scheme.setRemainingBudget(
                money(scheme.getBudgetLimit())
                        .subtract(allocatedAmount)
                        .max(BigDecimal.ZERO)
                        .setScale(2, RoundingMode.HALF_UP)
        );
        decisionSchemeMapper.updateById(scheme);
    }

    private void initializeTotals(DecisionScheme scheme) {
        scheme.setTotalCandidates(0);
        scheme.setSelectedItems(0);
        scheme.setUnmetItems(0);
        scheme.setTotalSuggestedQuantity(0);
        scheme.setTotalAllocatedQuantity(0);
        scheme.setSuggestedAmount(BigDecimal.ZERO.setScale(2));
        scheme.setAllocatedAmount(BigDecimal.ZERO.setScale(2));
        scheme.setRemainingBudget(money(scheme.getBudgetLimit()));
    }

    private DecisionScheme requireSchemeForUpdate(Long schemeId) {
        DecisionScheme scheme = decisionSchemeMapper.selectForUpdate(schemeId);
        if (scheme == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "决策方案不存在");
        }
        return scheme;
    }

    private Store requireEnabledStore(Long storeId) {
        Store store = storeMapper.selectById(storeId);
        if (store == null || !Boolean.TRUE.equals(store.getEnabled())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "门店不存在或已停用");
        }
        return store;
    }

    private ProductCategory requireEnabledCategory(Long categoryId) {
        if (categoryId == null) {
            return null;
        }
        ProductCategory category = productCategoryMapper.selectById(categoryId);
        if (category == null || !Boolean.TRUE.equals(category.getEnabled())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "商品分类不存在或已停用");
        }
        return category;
    }

    private InventoryRiskType parseRiskType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        InventoryRiskType riskType;
        try {
            riskType = InventoryRiskType.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "riskType仅支持 STOCKOUT、LOW_STOCK"
            );
        }
        if (riskType != InventoryRiskType.STOCKOUT
                && riskType != InventoryRiskType.LOW_STOCK) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "智能补货方案只处理 STOCKOUT、LOW_STOCK 风险"
            );
        }
        return riskType;
    }

    private InventoryRiskType parseStoredRiskType(String value) {
        return StringUtils.hasText(value)
                ? InventoryRiskType.valueOf(value)
                : null;
    }

    private DemandForecastMethod parseForecastMethod(String value) {
        if (!StringUtils.hasText(value)) {
            return DEFAULT_FORECAST_METHOD;
        }
        try {
            return DemandForecastMethod.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            );
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "forecastMethod仅支持 MOVING_AVERAGE、WEIGHTED_MOVING_AVERAGE"
            );
        }
    }

    private int resolveHorizonDays(Integer value) {
        int horizonDays = value == null ? DEFAULT_FORECAST_HORIZON_DAYS : value;
        if (horizonDays != 7 && horizonDays != 14) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预测周期仅支持7或14天");
        }
        return horizonDays;
    }

    private String normalizeStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return DecisionSchemeStatus.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            ).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "status仅支持 DRAFT、CONVERTED"
            );
        }
    }

    private void enrichSchemeHeader(DecisionSchemeListItemResponse header) {
        header.setStatusName(enumName(
                DecisionSchemeStatus.class,
                header.getStatus(),
                DecisionSchemeStatus::getDisplayName
        ));
        header.setForecastMethodName(enumName(
                DemandForecastMethod.class,
                header.getForecastMethod(),
                DemandForecastMethod::getDisplayName
        ));
        header.setRiskTypeName(
                StringUtils.hasText(header.getRiskType())
                        ? enumName(
                                InventoryRiskType.class,
                                header.getRiskType(),
                                InventoryRiskType::getDisplayName
                        )
                        : "即将缺货、库存偏低"
        );
        if (header.getCategoryId() == null) {
            header.setCategoryName("全部分类");
        }
        header.setFulfillmentModeName(
                PURCHASE_ONLY_MODE.equals(header.getFulfillmentMode())
                        ? "仅供应商采购"
                        : TRANSFER_FIRST_MODE.equals(header.getFulfillmentMode())
                        ? "调拨优先、采购兜底"
                        : header.getFulfillmentMode()
        );
    }

    private void enrichSchemeItem(DecisionSchemeItemResponse item) {
        item.setRiskTypeName(enumName(
                InventoryRiskType.class,
                item.getRiskType(),
                InventoryRiskType::getDisplayName
        ));
        item.setSeverityName(enumName(
                InventoryRiskSeverity.class,
                item.getSeverity(),
                InventoryRiskSeverity::getDisplayName
        ));
        item.setAllocationStatusName(enumName(
                DecisionAllocationStatus.class,
                item.getAllocationStatus(),
                DecisionAllocationStatus::getDisplayName
        ));
        item.setFulfillmentTypeName(enumName(
                DecisionFulfillmentType.class,
                item.getFulfillmentType(),
                DecisionFulfillmentType::getDisplayName
        ));
    }


    private void enrichTransferAllocation(DecisionTransferAllocationResponse allocation) {
        allocation.setSourceRiskTypeName(enumName(
                InventoryRiskType.class,
                allocation.getSourceRiskType(),
                InventoryRiskType::getDisplayName
        ));
    }

    private <E extends Enum<E>> String enumName(
            Class<E> enumClass,
            String value,
            Function<E, String> displayName
    ) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return displayName.apply(Enum.valueOf(enumClass, value));
        } catch (RuntimeException exception) {
            return value;
        }
    }

    private DecisionAllocationStatus resolveAllocationStatus(
            int suggestedQuantity,
            int allocatedQuantity
    ) {
        if (allocatedQuantity <= 0) {
            return DecisionAllocationStatus.UNFUNDED;
        }
        if (allocatedQuantity >= suggestedQuantity) {
            return DecisionAllocationStatus.FULL;
        }
        return DecisionAllocationStatus.PARTIAL;
    }

    private DecisionFulfillmentType resolveFulfillmentType(
            int transferQuantity,
            int purchaseQuantity
    ) {
        if (transferQuantity > 0 && purchaseQuantity > 0) {
            return DecisionFulfillmentType.MIXED;
        }
        if (transferQuantity > 0) {
            return DecisionFulfillmentType.TRANSFER;
        }
        return DecisionFulfillmentType.PURCHASE;
    }

    private int resolvePurchaseQuantity(DecisionSchemeItem item) {
        if (item.getPurchaseQuantity() != null) {
            return valueOrZero(item.getPurchaseQuantity());
        }
        return Math.max(
                0,
                valueOrZero(item.getAllocatedQuantity())
                        - valueOrZero(item.getTransferQuantity())
        );
    }

    private String buildHybridAllocationReason(
            int transferQuantity,
            int purchaseQuantity,
            int unmetQuantity,
            String purchaseReason
    ) {
        StringBuilder reason = new StringBuilder();
        if (transferQuantity > 0) {
            reason.append("安全门店调拨").append(transferQuantity).append("件");
        }
        if (purchaseQuantity > 0) {
            if (!reason.isEmpty()) {
                reason.append("；");
            }
            reason.append("预算采购").append(purchaseQuantity).append("件");
        }
        if (unmetQuantity > 0) {
            if (!reason.isEmpty()) {
                reason.append("；");
            }
            reason.append("仍未满足").append(unmetQuantity).append("件");
        }
        if (StringUtils.hasText(purchaseReason)) {
            reason.append("；采购说明：").append(purchaseReason);
        }
        return reason.isEmpty() ? "未形成可执行数量" : reason.toString();
    }

    private String resolveManualAdjustmentReason(
            String reason,
            int allocatedQuantity,
            int suggestedQuantity
    ) {
        if (reason != null) {
            return "运营人员调整：" + reason;
        }
        if (allocatedQuantity == 0) {
            return "运营人员手工取消本商品预算分配";
        }
        if (allocatedQuantity < suggestedQuantity) {
            return "运营人员在预算范围内手工减少分配数量";
        }
        return "运营人员恢复为完整建议数量";
    }

    private String buildDecisionNote(boolean preferTransfer) {
        if (preferTransfer) {
            return "阶段三已启用真实调拨计算：先保护调出门店安全库存，再按同城和积压优先分配调拨，剩余缺口进入采购预算。";
        }
        return "本方案关闭门店调拨，仅按供应商采购和预算约束生成。";
    }

    private String buildGenerationSnapshot(
            DecisionScheme scheme,
            List<InventoryRiskItemResponse> risks,
            DecisionBudgetAllocation purchaseAllocation,
            Map<Long, TransferSuggestionPlan> transferPlans
    ) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("storeId", scheme.getStoreId());
        snapshot.put("categoryId", scheme.getCategoryId());
        snapshot.put("riskType", scheme.getRiskType());
        snapshot.put("onlyHighRisk", scheme.getOnlyHighRisk());
        snapshot.put("forecastHorizonDays", scheme.getForecastHorizonDays());
        snapshot.put("forecastMethod", scheme.getForecastMethod());
        snapshot.put("budgetLimit", scheme.getBudgetLimit());
        snapshot.put("preferTransfer", scheme.getPreferTransfer());
        snapshot.put("fulfillmentMode", scheme.getFulfillmentMode());
        snapshot.put("candidateProductIds", risks.stream()
                .map(InventoryRiskItemResponse::getProductId)
                .toList());
        snapshot.put("budgetAllocationRules", BUDGET_RULES);
        snapshot.put("totalSuggestedQuantity", scheme.getTotalSuggestedQuantity());
        snapshot.put("totalAllocatedQuantity", scheme.getTotalAllocatedQuantity());
        snapshot.put("totalTransferQuantity", transferPlans.values().stream()
                .mapToInt(TransferSuggestionPlan::allocatedQuantity)
                .sum());
        snapshot.put("totalPurchaseQuantity", purchaseAllocation.results().stream()
                .mapToInt(DecisionAllocationResult::allocatedQuantity)
                .sum());
        snapshot.put("suggestedAmount", scheme.getSuggestedAmount());
        snapshot.put("allocatedPurchaseAmount", scheme.getAllocatedAmount());
        snapshot.put("remainingBudget", scheme.getRemainingBudget());
        snapshot.put("generatedAt", LocalDateTime.now());
        return writeJson(snapshot, "决策方案生成快照保存失败");
    }

    private String buildItemSnapshot(
            InventoryRiskItemResponse risk,
            TransferSuggestionPlan transferPlan,
            DecisionAllocationResult purchaseResult,
            int suggestedQuantity
    ) {
        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("storeId", risk.getStoreId());
        snapshot.put("productId", risk.getProductId());
        snapshot.put("riskType", risk.getRiskType().name());
        snapshot.put("severity", risk.getSeverity().name());
        snapshot.put("availableQuantity", risk.getAvailableQuantity());
        snapshot.put("salesLast7Days", risk.getSalesLast7Days());
        snapshot.put("salesLast14Days", risk.getSalesLast14Days());
        snapshot.put("salesLast30Days", risk.getSalesLast30Days());
        snapshot.put("forecastMethod", risk.getForecastMethod().name());
        snapshot.put("forecastHorizonDays", risk.getForecastHorizonDays());
        snapshot.put("forecastDailyAverage", risk.getForecastDailyAverage());
        snapshot.put("forecastDemand", risk.getForecastDemand());
        snapshot.put("sellableDays", risk.getSellableDays());
        snapshot.put("leadTimeDays", risk.getLeadTimeDays());
        snapshot.put("safetyStockDays", risk.getSafetyStockDays());
        snapshot.put("packSize", risk.getPackSize());
        snapshot.put("minOrderQty", risk.getMinOrderQty());
        snapshot.put("suggestedQuantity", suggestedQuantity);
        snapshot.put("transferQuantity", transferPlan.allocatedQuantity());
        snapshot.put("purchaseNeedAfterTransfer", purchaseResult.candidate().suggestedQuantity());
        snapshot.put("purchaseQuantity", purchaseResult.allocatedQuantity());
        snapshot.put("allocatedQuantity", transferPlan.allocatedQuantity()
                + purchaseResult.allocatedQuantity());
        snapshot.put("unmetQuantity", Math.max(
                0,
                suggestedQuantity
                        - transferPlan.allocatedQuantity()
                        - purchaseResult.allocatedQuantity()
        ));
        snapshot.put("unitPurchasePrice", purchaseResult.candidate().unitPurchasePrice());
        snapshot.put("priorityRank", purchaseResult.priorityRank());
        snapshot.put("priorityReason", purchaseResult.priorityReason());
        snapshot.put("purchaseAllocationStatus", purchaseResult.allocationStatus().name());
        snapshot.put("purchaseAllocationReason", purchaseResult.allocationReason());
        snapshot.put("transferSourceCount", transferPlan.allocations().size());
        snapshot.put("transferAllocations", transferPlan.allocations());
        snapshot.put("capturedAt", LocalDateTime.now());
        return writeJson(snapshot, "决策明细计算快照保存失败");
    }

    private String updateItemSnapshotForManualAdjustment(
            DecisionSchemeItem item,
            int previousAllocatedQuantity,
            String reason,
            Long adjustedBy
    ) {
        try {
            JsonNode parsed = objectMapper.readTree(item.getCalcSnapshot());
            ObjectNode root;
            if (parsed != null && parsed.isObject()) {
                root = (ObjectNode) parsed;
            } else {
                root = objectMapper.createObjectNode();
                if (parsed == null) {
                    root.putNull("originalSnapshot");
                } else {
                    root.set("originalSnapshot", parsed);
                }
            }
            root.put("previousAllocatedQuantity", previousAllocatedQuantity);
            root.put("allocatedQuantity", valueOrZero(item.getAllocatedQuantity()));
            root.put("transferQuantity", valueOrZero(item.getTransferQuantity()));
            root.put("purchaseQuantity", valueOrZero(item.getPurchaseQuantity()));
            root.put("unmetQuantity", valueOrZero(item.getUnmetQuantity()));
            root.put("allocatedAmount", money(item.getAllocatedAmount()));
            root.put("allocationStatus", item.getAllocationStatus());
            root.put("allocationReason", item.getAllocationReason());
            if (reason == null) {
                root.putNull("manualAdjustmentReason");
            } else {
                root.put("manualAdjustmentReason", reason);
            }
            if (adjustedBy == null) {
                root.putNull("adjustedBy");
            } else {
                root.put("adjustedBy", adjustedBy.longValue());
            }
            root.put("adjustedAt", LocalDateTime.now().toString());
            return objectMapper.writeValueAsString(root);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(
                    ResultCode.INTERNAL_SERVER_ERROR,
                    "决策明细人工调整快照保存失败"
            );
        }
    }

    private String writeJson(Map<String, Object> value, String errorMessage) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, errorMessage);
        }
    }

    private String generateSchemeNo() {
        String timePart = LocalDateTime.now().format(SCHEME_NO_TIME_FORMAT);
        String randomPart = UUID.randomUUID()
                .toString()
                .replace("-", "")
                .substring(0, 6)
                .toUpperCase(Locale.ROOT);
        return "DS-" + timePart + "-" + randomPart;
    }

    private void validateDateRange(DecisionSchemeQuery query) {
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

    private BigDecimal money(BigDecimal value) {
        return value == null
                ? BigDecimal.ZERO.setScale(2)
                : value.setScale(2, RoundingMode.HALF_UP);
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }
}
