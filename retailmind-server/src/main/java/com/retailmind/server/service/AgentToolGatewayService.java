package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.retailmind.server.common.enums.AgentConfirmationStatus;
import com.retailmind.server.common.enums.AgentToolName;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.dto.agent.AgentDraftPreparationResponse;
import com.retailmind.server.dto.agent.AgentTaskEventResponse;
import com.retailmind.server.dto.agent.AgentToolDefinitionResponse;
import com.retailmind.server.dto.agent.AgentToolResult;
import com.retailmind.server.dto.agent.AgentWriteConfirmationResponse;
import com.retailmind.server.dto.agent.CalculateReplenishmentToolRequest;
import com.retailmind.server.dto.agent.GetReplenishmentDetailToolRequest;
import com.retailmind.server.dto.agent.PrepareReplenishmentDraftToolRequest;
import com.retailmind.server.dto.agent.QueryInventoryRiskToolRequest;
import com.retailmind.server.dto.agent.QueryProductSalesToolRequest;
import com.retailmind.server.dto.agent.QueryStoreInventoryToolRequest;
import com.retailmind.server.dto.agent.QuerySupplierRuleToolRequest;
import com.retailmind.server.dto.agent.ReplenishmentCalculationToolResponse;
import com.retailmind.server.dto.agent.StoreInventoryToolResponse;
import com.retailmind.server.dto.agent.SupplierRuleToolResponse;
import com.retailmind.server.dto.inventory.InventoryRiskDetailResponse;
import com.retailmind.server.dto.inventory.InventoryRiskPageResponse;
import com.retailmind.server.dto.inventory.InventoryRiskQuery;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanDetailResponse;
import com.retailmind.server.dto.sales.SalesStatisticsResponse;
import com.retailmind.server.entity.AgentWriteConfirmation;
import com.retailmind.server.entity.Inventory;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.ReplenishmentPlan;
import com.retailmind.server.entity.Store;
import com.retailmind.server.entity.Supplier;
import com.retailmind.server.entity.SupplierProduct;
import com.retailmind.server.mapper.InventoryMapper;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.ReplenishmentPlanMapper;
import com.retailmind.server.mapper.StoreMapper;
import com.retailmind.server.mapper.SupplierMapper;
import com.retailmind.server.mapper.SupplierProductMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class AgentToolGatewayService {

    private final AgentToolAuditService auditService;
    private final AgentWriteExecutionService writeExecutionService;
    private final AgentTaskSseService sseService;
    private final InventoryRiskService inventoryRiskService;
    private final SalesStatisticsService salesStatisticsService;
    private final ReplenishmentPlanService replenishmentPlanService;
    private final InventoryMapper inventoryMapper;
    private final StoreMapper storeMapper;
    private final ProductMapper productMapper;
    private final SupplierProductMapper supplierProductMapper;
    private final SupplierMapper supplierMapper;
    private final ReplenishmentPlanMapper replenishmentPlanMapper;

    public List<AgentToolDefinitionResponse> listToolDefinitions() {
        return List.of(
                new AgentToolDefinitionResponse(
                        AgentToolName.QUERY_INVENTORY_RISK.getCode(),
                        AgentToolName.QUERY_INVENTORY_RISK.getCategory().name(),
                        "按门店、分类和风险类型查询库存风险及计算依据",
                        false,
                        List.of("OPERATOR", "PURCHASER")
                ),
                new AgentToolDefinitionResponse(
                        AgentToolName.QUERY_STORE_INVENTORY.getCode(),
                        AgentToolName.QUERY_STORE_INVENTORY.getCategory().name(),
                        "查询指定门店商品的现货、在途、预留和可用库存",
                        false,
                        List.of("OPERATOR", "PURCHASER")
                ),
                new AgentToolDefinitionResponse(
                        AgentToolName.QUERY_PRODUCT_SALES.getCode(),
                        AgentToolName.QUERY_PRODUCT_SALES.getCategory().name(),
                        "查询指定门店商品的7/14/30天销量、趋势和星期特征",
                        false,
                        List.of("OPERATOR", "PURCHASER")
                ),
                new AgentToolDefinitionResponse(
                        AgentToolName.QUERY_SUPPLIER_RULE.getCode(),
                        AgentToolName.QUERY_SUPPLIER_RULE.getCategory().name(),
                        "查询交货周期、安全库存天数、整箱和最小起订量规则",
                        false,
                        List.of("OPERATOR", "PURCHASER")
                ),
                new AgentToolDefinitionResponse(
                        AgentToolName.CALCULATE_REPLENISHMENT.getCode(),
                        AgentToolName.CALCULATE_REPLENISHMENT.getCategory().name(),
                        "调用Java确定性规则计算建议补货量并返回完整步骤",
                        false,
                        List.of("OPERATOR", "PURCHASER")
                ),
                new AgentToolDefinitionResponse(
                        AgentToolName.GET_REPLENISHMENT_DETAIL.getCode(),
                        AgentToolName.GET_REPLENISHMENT_DETAIL.getCategory().name(),
                        "查询补货计划、明细及审批记录",
                        false,
                        List.of("OPERATOR", "PURCHASER")
                ),
                new AgentToolDefinitionResponse(
                        AgentToolName.CREATE_REPLENISHMENT_DRAFT.getCode(),
                        AgentToolName.CREATE_REPLENISHMENT_DRAFT.getCategory().name(),
                        "在人工确认、权限校验和幂等校验后创建补货草稿",
                        true,
                        List.of("OPERATOR")
                )
        );
    }

    public AgentToolResult<InventoryRiskPageResponse> queryInventoryRisk(
            QueryInventoryRiskToolRequest request,
            LoginUser loginUser
    ) {
        return executeRead(
                request.taskId(),
                AgentToolName.QUERY_INVENTORY_RISK,
                request,
                loginUser,
                () -> {
                    InventoryRiskQuery query = new InventoryRiskQuery();
                    query.setPage(request.page() == null ? 1 : request.page());
                    query.setSize(request.size() == null ? 20 : request.size());
                    query.setStoreId(request.storeId());
                    query.setCategoryId(request.categoryId());
                    query.setKeyword(request.keyword());
                    query.setRiskType(request.riskType());
                    query.setSeverity(request.severity());
                    query.setHorizonDays(request.horizonDays());
                    query.setForecastMethod(request.forecastMethod());
                    return inventoryRiskService.queryRisks(query);
                }
        );
    }

    public AgentToolResult<StoreInventoryToolResponse> queryStoreInventory(
            QueryStoreInventoryToolRequest request,
            LoginUser loginUser
    ) {
        return executeRead(
                request.taskId(),
                AgentToolName.QUERY_STORE_INVENTORY,
                request,
                loginUser,
                () -> buildStoreInventory(request.storeId(), request.productId())
        );
    }

    public AgentToolResult<SalesStatisticsResponse> queryProductSales(
            QueryProductSalesToolRequest request,
            LoginUser loginUser
    ) {
        return executeRead(
                request.taskId(),
                AgentToolName.QUERY_PRODUCT_SALES,
                request,
                loginUser,
                () -> salesStatisticsService.getStatistics(request.storeId(), request.productId())
        );
    }

    public AgentToolResult<List<SupplierRuleToolResponse>> querySupplierRule(
            QuerySupplierRuleToolRequest request,
            LoginUser loginUser
    ) {
        return executeRead(
                request.taskId(),
                AgentToolName.QUERY_SUPPLIER_RULE,
                request,
                loginUser,
                () -> buildSupplierRules(request.productId(), request.supplierId())
        );
    }

    public AgentToolResult<ReplenishmentCalculationToolResponse> calculateReplenishment(
            CalculateReplenishmentToolRequest request,
            LoginUser loginUser
    ) {
        return executeRead(
                request.taskId(),
                AgentToolName.CALCULATE_REPLENISHMENT,
                request,
                loginUser,
                () -> {
                    InventoryRiskDetailResponse detail = inventoryRiskService.getRiskDetail(
                            request.storeId(),
                            request.productId(),
                            request.horizonDays(),
                            request.forecastMethod()
                    );
                    int quantity = detail.item().getFinalReplenishmentQuantity();
                    String conclusion = quantity > 0
                            ? "建议补货 " + quantity + " 件，数量已应用整箱和最小起订量规则。"
                            : "当前无需补货。";
                    return new ReplenishmentCalculationToolResponse(
                            request.storeId(),
                            request.productId(),
                            quantity,
                            conclusion,
                            detail
                    );
                }
        );
    }

    public AgentToolResult<ReplenishmentPlanDetailResponse> getReplenishmentDetail(
            GetReplenishmentDetailToolRequest request,
            LoginUser loginUser
    ) {
        return executeRead(
                request.taskId(),
                AgentToolName.GET_REPLENISHMENT_DETAIL,
                request,
                loginUser,
                () -> {
                    ReplenishmentPlan plan = replenishmentPlanMapper.selectById(request.planId());
                    if (plan == null) {
                        throw new BusinessException(ResultCode.NOT_FOUND, "补货计划不存在");
                    }
                    if (!"PURCHASER".equals(loginUser.getRoleCode())
                            && !plan.getCreatedBy().equals(loginUser.getUserId())) {
                        throw new BusinessException(ResultCode.FORBIDDEN, "无权查看其他用户的补货计划");
                    }
                    return replenishmentPlanService.getPlanDetail(request.planId());
                }
        );
    }

    public AgentDraftPreparationResponse prepareReplenishmentDraft(
            PrepareReplenishmentDraftToolRequest request,
            LoginUser loginUser
    ) {
        return writeExecutionService.prepareDraft(request, loginUser);
    }

    public AgentToolResult<ReplenishmentPlanDetailResponse> confirmReplenishmentDraft(
            Long confirmationId,
            LoginUser loginUser
    ) {
        AgentWriteConfirmation confirmation =
                writeExecutionService.requireConfirmation(confirmationId, loginUser);
        if (AgentConfirmationStatus.EXECUTED.name().equals(confirmation.getStatus())) {
            ReplenishmentPlanDetailResponse existing = replenishmentPlanService.getPlanDetail(
                    confirmation.getResultBusinessId()
            );
            return new AgentToolResult<>(
                    confirmation.getTaskId(),
                    null,
                    AgentToolName.CREATE_REPLENISHMENT_DRAFT.getCode(),
                    true,
                    existing,
                    0L,
                    LocalDateTime.now()
            );
        }

        AgentToolAuditService.CallContext context = auditService.beginConfirmedWriteCall(
                confirmation.getTaskId(),
                AgentToolName.CREATE_REPLENISHMENT_DRAFT,
                Map.of("confirmationId", confirmationId),
                confirmation.getIdempotencyKey(),
                loginUser
        );
        sendStarted(context);
        try {
            ReplenishmentPlanDetailResponse result =
                    writeExecutionService.executeDraft(confirmationId, loginUser);
            long duration = auditService.markSuccess(context, result);
            auditService.markTaskSucceeded(context.taskId(), result);
            sendSucceeded(context, result, duration, "补货草稿已创建");
            return new AgentToolResult<>(
                    context.taskId(),
                    context.callId(),
                    context.tool().getCode(),
                    true,
                    result,
                    duration,
                    LocalDateTime.now()
            );
        } catch (RuntimeException exception) {
            long duration = auditService.markFailure(context, exception);
            writeExecutionService.restoreWaitingAfterFailure(confirmationId, exception.getMessage());
            sendFailed(context, exception, duration);
            throw exception;
        }
    }

    public AgentWriteConfirmationResponse rejectReplenishmentDraft(
            Long confirmationId,
            String reason,
            LoginUser loginUser
    ) {
        return writeExecutionService.reject(confirmationId, reason, loginUser);
    }

    private <T> AgentToolResult<T> executeRead(
            Long taskId,
            AgentToolName tool,
            Object request,
            LoginUser loginUser,
            java.util.function.Supplier<T> supplier
    ) {
        AgentToolAuditService.CallContext context = auditService.beginCall(
                taskId,
                tool,
                request,
                null,
                loginUser
        );
        sendStarted(context);
        try {
            T result = supplier.get();
            long duration = auditService.markSuccess(context, result);
            sendSucceeded(context, result, duration, "工具调用完成");
            return new AgentToolResult<>(
                    taskId,
                    context.callId(),
                    tool.getCode(),
                    true,
                    result,
                    duration,
                    LocalDateTime.now()
            );
        } catch (RuntimeException exception) {
            long duration = auditService.markFailure(context, exception);
            sendFailed(context, exception, duration);
            throw exception;
        }
    }

    private StoreInventoryToolResponse buildStoreInventory(Long storeId, Long productId) {
        Store store = storeMapper.selectById(storeId);
        if (store == null || !Boolean.TRUE.equals(store.getEnabled())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "门店不存在或已停用");
        }
        Product product = productMapper.selectById(productId);
        if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "商品不存在或已停用");
        }
        Inventory inventory = inventoryMapper.selectOne(
                new LambdaQueryWrapper<Inventory>()
                        .eq(Inventory::getStoreId, storeId)
                        .eq(Inventory::getProductId, productId)
                        .last("LIMIT 1")
        );
        if (inventory == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "门店商品库存记录不存在");
        }
        int current = valueOrZero(inventory.getCurrentQuantity());
        int inTransit = valueOrZero(inventory.getInTransitQuantity());
        int reserved = valueOrZero(inventory.getReservedQuantity());
        return new StoreInventoryToolResponse(
                storeId,
                store.getStoreCode(),
                store.getStoreName(),
                productId,
                product.getProductCode(),
                product.getProductName(),
                current,
                inTransit,
                reserved,
                current + inTransit - reserved,
                inventory.getUpdatedAt()
        );
    }

    private List<SupplierRuleToolResponse> buildSupplierRules(Long productId, Long supplierId) {
        Product product = productMapper.selectById(productId);
        if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "商品不存在或已停用");
        }
        List<SupplierProduct> rules = supplierProductMapper.selectList(
                new LambdaQueryWrapper<SupplierProduct>()
                        .eq(SupplierProduct::getProductId, productId)
                        .eq(supplierId != null, SupplierProduct::getSupplierId, supplierId)
                        .eq(SupplierProduct::getEnabled, true)
                        .orderByAsc(SupplierProduct::getPurchasePrice)
                        .orderByAsc(SupplierProduct::getSupplierId)
        );
        if (rules.isEmpty()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "未找到可用供应商规则");
        }

        List<SupplierRuleToolResponse> result = new ArrayList<>();
        for (SupplierProduct rule : rules) {
            Supplier supplier = supplierMapper.selectById(rule.getSupplierId());
            if (supplier == null || !Boolean.TRUE.equals(supplier.getEnabled())) {
                continue;
            }
            result.add(new SupplierRuleToolResponse(
                    supplier.getId(),
                    supplier.getSupplierCode(),
                    supplier.getSupplierName(),
                    product.getId(),
                    product.getProductCode(),
                    product.getProductName(),
                    valueOrZero(rule.getLeadTimeDays()),
                    valueOrZero(rule.getSafetyStockDays()),
                    valueOrZero(rule.getPackSize()),
                    valueOrZero(rule.getMinOrderQty()),
                    rule.getPurchasePrice()
            ));
        }
        if (result.isEmpty()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "供应商规则存在但供应商已停用");
        }
        return result;
    }

    private void sendStarted(AgentToolAuditService.CallContext context) {
        sseService.send(new AgentTaskEventResponse(
                context.taskId(),
                "tool_started",
                "RUNNING",
                context.tool().getCode(),
                "开始调用受控业务工具 " + context.tool().getCode(),
                Map.of("callId", context.callId()),
                LocalDateTime.now()
        ));
    }

    private void sendSucceeded(
            AgentToolAuditService.CallContext context,
            Object result,
            long duration,
            String message
    ) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("callId", context.callId());
        data.put("durationMs", duration);
        data.put("result", result);
        sseService.send(new AgentTaskEventResponse(
                context.taskId(),
                "tool_succeeded",
                "RUNNING",
                context.tool().getCode(),
                message,
                data,
                LocalDateTime.now()
        ));
    }

    private void sendFailed(
            AgentToolAuditService.CallContext context,
            RuntimeException exception,
            long duration
    ) {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("callId", context.callId());
        data.put("durationMs", duration);
        data.put("error", exception.getMessage());
        sseService.send(new AgentTaskEventResponse(
                context.taskId(),
                "tool_failed",
                "RUNNING",
                context.tool().getCode(),
                exception.getMessage(),
                data,
                LocalDateTime.now()
        ));
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }
}
