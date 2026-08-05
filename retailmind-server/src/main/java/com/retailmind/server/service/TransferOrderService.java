package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.DemandForecastMethod;
import com.retailmind.server.common.enums.InventoryTransactionType;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.enums.TransferActionType;
import com.retailmind.server.common.enums.TransferOrderStatus;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.review.InventoryTransactionCommand;
import com.retailmind.server.dto.transfer.CreateTransferOrderRequest;
import com.retailmind.server.dto.transfer.TransferActionLogResponse;
import com.retailmind.server.dto.transfer.TransferDecisionRequest;
import com.retailmind.server.dto.transfer.TransferOperationRequest;
import com.retailmind.server.dto.transfer.TransferOrderDetailResponse;
import com.retailmind.server.dto.transfer.TransferOrderItemRequest;
import com.retailmind.server.dto.transfer.TransferOrderItemResponse;
import com.retailmind.server.dto.transfer.TransferOrderListItemResponse;
import com.retailmind.server.dto.transfer.TransferOrderQuery;
import com.retailmind.server.dto.transfer.TransferSuggestionItemResponse;
import com.retailmind.server.entity.DecisionScheme;
import com.retailmind.server.entity.DecisionTransferAllocation;
import com.retailmind.server.entity.Inventory;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.Store;
import com.retailmind.server.entity.TransferActionLog;
import com.retailmind.server.entity.TransferOrder;
import com.retailmind.server.entity.TransferOrderItem;
import com.retailmind.server.mapper.InventoryMapper;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.StoreMapper;
import com.retailmind.server.mapper.TransferActionLogMapper;
import com.retailmind.server.mapper.TransferOrderItemMapper;
import com.retailmind.server.mapper.TransferOrderMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class TransferOrderService {

    private static final DateTimeFormatter ORDER_NO_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmssSSS");

    private final TransferOrderMapper transferOrderMapper;
    private final TransferOrderItemMapper transferOrderItemMapper;
    private final TransferActionLogMapper transferActionLogMapper;
    private final InventoryMapper inventoryMapper;
    private final StoreMapper storeMapper;
    private final ProductMapper productMapper;
    private final TransferSuggestionService transferSuggestionService;
    private final InventoryTransactionService inventoryTransactionService;
    private final ObjectMapper objectMapper;

    public PageResponse<TransferOrderListItemResponse> queryOrders(
            TransferOrderQuery query,
            LoginUser loginUser
    ) {
        validateDateRange(query);
        String status = normalizeStatus(query.getStatus());
        Long createdBy = "OPERATOR".equals(loginUser.getRoleCode())
                ? loginUser.getUserId()
                : query.getCreatedBy();
        Page<TransferOrderListItemResponse> page = new Page<>(query.getPage(), query.getSize());
        IPage<TransferOrderListItemResponse> result = transferOrderMapper.selectOrderPage(
                page,
                normalizeText(query.getKeyword()),
                query.getSourceStoreId(),
                query.getTargetStoreId(),
                createdBy,
                status,
                query.getStartDate(),
                query.getEndDate()
        );
        result.getRecords().forEach(this::enrichOrderHeader);
        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    public TransferOrderDetailResponse getOrderDetail(Long orderId, LoginUser loginUser) {
        TransferOrderListItemResponse header = transferOrderMapper.selectOrderHeader(orderId);
        if (header == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "调拨单不存在");
        }
        if ("OPERATOR".equals(loginUser.getRoleCode())
                && !header.getCreatedBy().equals(loginUser.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能查看自己创建的调拨单");
        }
        enrichOrderHeader(header);
        List<TransferOrderItemResponse> items = transferOrderItemMapper.selectOrderItems(orderId);
        List<TransferActionLogResponse> logs = transferActionLogMapper.selectOrderLogs(orderId);
        logs.forEach(this::enrichActionLog);
        return new TransferOrderDetailResponse(header, items, logs);
    }

    @Transactional
    public TransferOrderDetailResponse createOrder(
            CreateTransferOrderRequest request,
            LoginUser loginUser
    ) {
        return createOrderInternal(request, loginUser, false);
    }

    private TransferOrderDetailResponse createOrderInternal(
            CreateTransferOrderRequest request,
            LoginUser loginUser,
            boolean allowDecisionSchemeSource
    ) {
        if (!allowDecisionSchemeSource && request.decisionSchemeId() != null) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "手工创建调拨单不能指定decisionSchemeId"
            );
        }
        Store sourceStore = requireEnabledStore(request.sourceStoreId(), "调出门店");
        Store targetStore = requireEnabledStore(request.targetStoreId(), "调入门店");
        if (sourceStore.getId().equals(targetStore.getId())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "调出门店和调入门店不能相同");
        }
        ensureNoDuplicateProducts(request.items());

        TransferOrder order = new TransferOrder();
        order.setTransferNo(generateTransferNo());
        order.setSourceStoreId(sourceStore.getId());
        order.setTargetStoreId(targetStore.getId());
        order.setDecisionSchemeId(request.decisionSchemeId());
        order.setStatus(TransferOrderStatus.DRAFT.name());
        order.setTotalItems(0);
        order.setTotalQuantity(0);
        order.setCreatedBy(loginUser.getUserId());
        order.setRemark(normalizeText(request.remark()));
        order.setRequestSnapshot(writeJson(Map.of(
                "sourceStoreId", sourceStore.getId(),
                "targetStoreId", targetStore.getId(),
                "createdBy", loginUser.getUserId(),
                "createdAt", LocalDateTime.now().toString()
        ), "调拨草稿快照保存失败"));
        transferOrderMapper.insert(order);

        List<TransferOrderItem> items = new ArrayList<>();
        for (TransferOrderItemRequest itemRequest : request.items()) {
            TransferOrderItem item = buildValidatedItem(
                    order.getId(),
                    sourceStore.getId(),
                    targetStore.getId(),
                    itemRequest.productId(),
                    itemRequest.requestedQuantity()
            );
            transferOrderItemMapper.insert(item);
            items.add(item);
        }
        applyTotals(order, items);
        transferOrderMapper.updateById(order);
        insertLog(
                order.getId(),
                TransferActionType.CREATE,
                null,
                TransferOrderStatus.DRAFT.name(),
                loginUser.getUserId(),
                "创建调拨草稿"
        );
        return getOrderDetail(order.getId(), loginUser);
    }

    @Transactional
    public List<TransferOrderDetailResponse> createDraftsFromDecisionAllocations(
            DecisionScheme scheme,
            List<DecisionTransferAllocation> allocations,
            LoginUser loginUser
    ) {
        if (allocations == null || allocations.isEmpty()) {
            return List.of();
        }
        Map<Long, List<DecisionTransferAllocation>> bySourceStore = allocations.stream()
                .collect(Collectors.groupingBy(
                        DecisionTransferAllocation::getSourceStoreId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));
        List<TransferOrderDetailResponse> result = new ArrayList<>();
        for (Map.Entry<Long, List<DecisionTransferAllocation>> entry : bySourceStore.entrySet()) {
            List<TransferOrderItemRequest> items = entry.getValue().stream()
                    .map(allocation -> new TransferOrderItemRequest(
                            allocation.getProductId(),
                            allocation.getAllocatedQuantity()
                    ))
                    .toList();
            CreateTransferOrderRequest request = new CreateTransferOrderRequest(
                    entry.getKey(),
                    scheme.getStoreId(),
                    scheme.getId(),
                    items,
                    "由决策方案" + scheme.getSchemeNo() + "自动生成"
            );
            result.add(createOrderInternal(request, loginUser, true));
        }
        return List.copyOf(result);
    }

    public List<TransferOrderDetailResponse> listByDecisionScheme(
            Long schemeId,
            LoginUser loginUser
    ) {
        List<TransferOrder> orders = transferOrderMapper.selectList(
                new LambdaQueryWrapper<TransferOrder>()
                        .eq(TransferOrder::getDecisionSchemeId, schemeId)
                        .orderByAsc(TransferOrder::getId)
        );
        return orders.stream()
                .map(order -> getOrderDetail(order.getId(), loginUser))
                .toList();
    }

    @Transactional
    public TransferOrderDetailResponse submit(Long orderId, LoginUser loginUser) {
        TransferOrder order = requireOrderForUpdate(orderId);
        requireOwner(order, loginUser);
        requireStatus(order, TransferOrderStatus.DRAFT);
        ensureOrderHasItems(orderId);
        int affected = transferOrderMapper.submitIfDraft(orderId, LocalDateTime.now());
        if (affected != 1) {
            throw stateChanged();
        }
        insertLog(orderId, TransferActionType.SUBMIT, TransferOrderStatus.DRAFT.name(),
                TransferOrderStatus.PENDING.name(), loginUser.getUserId(), "提交调拨审批");
        return getOrderDetail(orderId, loginUser);
    }

    @Transactional
    public TransferOrderDetailResponse approve(
            Long orderId,
            TransferDecisionRequest request,
            LoginUser loginUser
    ) {
        TransferOrder order = requireOrderForUpdate(orderId);
        requireStatus(order, TransferOrderStatus.PENDING);
        List<TransferOrderItem> items = transferOrderItemMapper.selectList(
                new LambdaQueryWrapper<TransferOrderItem>()
                        .eq(TransferOrderItem::getTransferOrderId, orderId)
                        .orderByAsc(TransferOrderItem::getProductId)
        );
        for (TransferOrderItem item : items) {
            revalidateAndReserve(order, item, loginUser.getUserId());
            item.setApprovedQuantity(item.getRequestedQuantity());
            transferOrderItemMapper.updateById(item);
        }
        int affected = transferOrderMapper.approveIfPending(
                orderId,
                loginUser.getUserId(),
                normalizeText(request.comment()),
                LocalDateTime.now()
        );
        if (affected != 1) {
            throw stateChanged();
        }
        insertLog(orderId, TransferActionType.APPROVE, TransferOrderStatus.PENDING.name(),
                TransferOrderStatus.APPROVED.name(), loginUser.getUserId(), request.comment());
        return getOrderDetail(orderId, loginUser);
    }

    @Transactional
    public TransferOrderDetailResponse reject(
            Long orderId,
            TransferDecisionRequest request,
            LoginUser loginUser
    ) {
        TransferOrder order = requireOrderForUpdate(orderId);
        requireStatus(order, TransferOrderStatus.PENDING);
        int affected = transferOrderMapper.rejectIfPending(
                orderId,
                loginUser.getUserId(),
                normalizeText(request.comment()),
                LocalDateTime.now()
        );
        if (affected != 1) {
            throw stateChanged();
        }
        insertLog(orderId, TransferActionType.REJECT, TransferOrderStatus.PENDING.name(),
                TransferOrderStatus.REJECTED.name(), loginUser.getUserId(), request.comment());
        return getOrderDetail(orderId, loginUser);
    }

    @Transactional
    public TransferOrderDetailResponse ship(
            Long orderId,
            TransferOperationRequest request,
            LoginUser loginUser
    ) {
        TransferOrder order = requireOrderForUpdate(orderId);
        requireStatus(order, TransferOrderStatus.APPROVED);
        List<TransferOrderItem> items = transferOrderItemMapper.selectList(
                new LambdaQueryWrapper<TransferOrderItem>()
                        .eq(TransferOrderItem::getTransferOrderId, orderId)
                        .orderByAsc(TransferOrderItem::getProductId)
        );
        for (TransferOrderItem item : items) {
            int quantity = valueOrZero(item.getApprovedQuantity());
            InventoryPair pair = lockInventoryPair(
                    order.getSourceStoreId(),
                    order.getTargetStoreId(),
                    item.getProductId()
            );
            Inventory source = pair.source();
            Inventory target = pair.target();
            if (valueOrZero(source.getCurrentQuantity()) < quantity
                    || valueOrZero(source.getReservedQuantity()) < quantity) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "调出门店库存或预留库存不足，不能发货");
            }
            int sourceBeforeCurrent = valueOrZero(source.getCurrentQuantity());
            int sourceBeforeInTransit = valueOrZero(source.getInTransitQuantity());
            int sourceBeforeReserved = valueOrZero(source.getReservedQuantity());
            int targetBeforeCurrent = valueOrZero(target.getCurrentQuantity());
            int targetBeforeInTransit = valueOrZero(target.getInTransitQuantity());
            int targetBeforeReserved = valueOrZero(target.getReservedQuantity());

            int sourceAfterCurrent = sourceBeforeCurrent - quantity;
            int sourceAfterReserved = sourceBeforeReserved - quantity;
            int targetAfterInTransit = targetBeforeInTransit + quantity;
            source.setCurrentQuantity(sourceAfterCurrent);
            source.setReservedQuantity(sourceAfterReserved);
            target.setInTransitQuantity(targetAfterInTransit);
            inventoryMapper.updateById(source);
            inventoryMapper.updateById(target);

            Map<String, Object> sourceSnapshot = new LinkedHashMap<>();
            sourceSnapshot.put("transferOrderId", orderId);
            sourceSnapshot.put("transferOrderItemId", item.getId());
            sourceSnapshot.put("sourceStoreId", order.getSourceStoreId());
            sourceSnapshot.put("targetStoreId", order.getTargetStoreId());
            sourceSnapshot.put("productId", item.getProductId());
            sourceSnapshot.put("quantity", quantity);
            inventoryTransactionService.record(new InventoryTransactionCommand(
                    order.getSourceStoreId(),
                    item.getProductId(),
                    InventoryTransactionType.TRANSFER_OUT,
                    sourceBeforeCurrent,
                    -quantity,
                    sourceAfterCurrent,
                    sourceBeforeInTransit,
                    0,
                    sourceBeforeInTransit,
                    sourceBeforeReserved,
                    -quantity,
                    sourceAfterReserved,
                    "TRANSFER_ORDER",
                    orderId,
                    loginUser.getUserId(),
                    "TRANSFER_SHIP_OUT:" + orderId + ":" + item.getId(),
                    "门店调拨发货出库",
                    sourceSnapshot,
                    LocalDateTime.now()
            ));

            Map<String, Object> targetSnapshot = new LinkedHashMap<>(sourceSnapshot);
            targetSnapshot.put("inventoryRole", "TARGET_IN_TRANSIT");
            inventoryTransactionService.record(new InventoryTransactionCommand(
                    order.getTargetStoreId(),
                    item.getProductId(),
                    InventoryTransactionType.TRANSFER_IN_TRANSIT,
                    targetBeforeCurrent,
                    0,
                    targetBeforeCurrent,
                    targetBeforeInTransit,
                    quantity,
                    targetAfterInTransit,
                    targetBeforeReserved,
                    0,
                    targetBeforeReserved,
                    "TRANSFER_ORDER",
                    orderId,
                    loginUser.getUserId(),
                    "TRANSFER_SHIP_IN_TRANSIT:" + orderId + ":" + item.getId(),
                    "门店调拨发货，调入库存转为在途",
                    targetSnapshot,
                    LocalDateTime.now()
            ));

            item.setShippedQuantity(quantity);
            transferOrderItemMapper.updateById(item);
        }
        int affected = transferOrderMapper.shipIfApproved(orderId, LocalDateTime.now());
        if (affected != 1) {
            throw stateChanged();
        }
        insertLog(orderId, TransferActionType.SHIP, TransferOrderStatus.APPROVED.name(),
                TransferOrderStatus.IN_TRANSIT.name(), loginUser.getUserId(), normalizeText(request.comment()));
        return getOrderDetail(orderId, loginUser);
    }

    @Transactional
    public TransferOrderDetailResponse receive(
            Long orderId,
            TransferOperationRequest request,
            LoginUser loginUser
    ) {
        TransferOrder order = requireOrderForUpdate(orderId);
        requireStatus(order, TransferOrderStatus.IN_TRANSIT);
        List<TransferOrderItem> items = transferOrderItemMapper.selectList(
                new LambdaQueryWrapper<TransferOrderItem>()
                        .eq(TransferOrderItem::getTransferOrderId, orderId)
                        .orderByAsc(TransferOrderItem::getProductId)
        );
        for (TransferOrderItem item : items) {
            int quantity = valueOrZero(item.getShippedQuantity());
            Inventory target = requireInventoryForUpdate(order.getTargetStoreId(), item.getProductId());
            if (valueOrZero(target.getInTransitQuantity()) < quantity) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "调入门店在途库存不足，不能确认收货");
            }
            int beforeCurrent = valueOrZero(target.getCurrentQuantity());
            int beforeInTransit = valueOrZero(target.getInTransitQuantity());
            int beforeReserved = valueOrZero(target.getReservedQuantity());
            int afterCurrent = beforeCurrent + quantity;
            int afterInTransit = beforeInTransit - quantity;
            target.setInTransitQuantity(afterInTransit);
            target.setCurrentQuantity(afterCurrent);
            inventoryMapper.updateById(target);

            Map<String, Object> transactionSnapshot = new LinkedHashMap<>();
            transactionSnapshot.put("transferOrderId", orderId);
            transactionSnapshot.put("transferOrderItemId", item.getId());
            transactionSnapshot.put("sourceStoreId", order.getSourceStoreId());
            transactionSnapshot.put("targetStoreId", order.getTargetStoreId());
            transactionSnapshot.put("productId", item.getProductId());
            transactionSnapshot.put("quantity", quantity);
            inventoryTransactionService.record(new InventoryTransactionCommand(
                    order.getTargetStoreId(),
                    item.getProductId(),
                    InventoryTransactionType.TRANSFER_IN,
                    beforeCurrent,
                    quantity,
                    afterCurrent,
                    beforeInTransit,
                    -quantity,
                    afterInTransit,
                    beforeReserved,
                    0,
                    beforeReserved,
                    "TRANSFER_ORDER",
                    orderId,
                    loginUser.getUserId(),
                    "TRANSFER_RECEIVE:" + orderId + ":" + item.getId(),
                    "门店调拨到货入库",
                    transactionSnapshot,
                    LocalDateTime.now()
            ));

            item.setReceivedQuantity(quantity);
            transferOrderItemMapper.updateById(item);
        }
        int affected = transferOrderMapper.completeIfInTransit(orderId, LocalDateTime.now());
        if (affected != 1) {
            throw stateChanged();
        }
        insertLog(orderId, TransferActionType.RECEIVE, TransferOrderStatus.IN_TRANSIT.name(),
                TransferOrderStatus.COMPLETED.name(), loginUser.getUserId(), normalizeText(request.comment()));
        return getOrderDetail(orderId, loginUser);
    }

    @Transactional
    public TransferOrderDetailResponse cancel(
            Long orderId,
            TransferOperationRequest request,
            LoginUser loginUser
    ) {
        TransferOrder order = requireOrderForUpdate(orderId);
        requireOwner(order, loginUser);
        if (!TransferOrderStatus.DRAFT.name().equals(order.getStatus())
                && !TransferOrderStatus.PENDING.name().equals(order.getStatus())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "只有草稿或待审批调拨单可以取消");
        }
        String fromStatus = order.getStatus();
        int affected = transferOrderMapper.cancelIfDraftOrPending(orderId);
        if (affected != 1) {
            throw stateChanged();
        }
        insertLog(orderId, TransferActionType.CANCEL, fromStatus,
                TransferOrderStatus.CANCELLED.name(), loginUser.getUserId(), normalizeText(request.comment()));
        return getOrderDetail(orderId, loginUser);
    }

    private TransferOrderItem buildValidatedItem(
            Long orderId,
            Long sourceStoreId,
            Long targetStoreId,
            Long productId,
            int requestedQuantity
    ) {
        Product product = productMapper.selectById(productId);
        if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "商品ID " + productId + " 不存在或已停用");
        }
        TransferSuggestionItemResponse source =
                transferSuggestionService.validateSourceAllocation(
                        targetStoreId,
                        sourceStoreId,
                        productId,
                        requestedQuantity,
                        7,
                        DemandForecastMethod.MOVING_AVERAGE
                );
        if (requestedQuantity % positiveOrDefault(source.getPackSize(), 1) != 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "调拨数量必须满足整箱规则");
        }

        TransferOrderItem item = new TransferOrderItem();
        item.setTransferOrderId(orderId);
        item.setProductId(productId);
        item.setRequestedQuantity(requestedQuantity);
        item.setApprovedQuantity(null);
        item.setShippedQuantity(null);
        item.setReceivedQuantity(null);
        item.setPackSize(source.getPackSize());
        item.setSourceCurrentQuantitySnapshot(source.getCurrentQuantity());
        item.setSourceReservedQuantitySnapshot(source.getReservedQuantity());
        item.setSourceProtectedQuantity(source.getProtectedQuantity());
        item.setSourceTransferableQuantity(source.getTransferableQuantity());
        item.setTargetShortageQuantity(transferSuggestionService.currentTargetNeed(
                targetStoreId,
                productId,
                7,
                DemandForecastMethod.MOVING_AVERAGE
        ));
        item.setAllocationReason(source.getAllocationReason());
        item.setCalcSnapshot(writeJson(Map.of(
                "sourceStoreId", sourceStoreId,
                "targetStoreId", targetStoreId,
                "productId", productId,
                "requestedQuantity", requestedQuantity,
                "sourceRiskType", source.getSourceRiskType(),
                "sourceCurrentQuantity", valueOrZero(source.getCurrentQuantity()),
                "sourceReservedQuantity", valueOrZero(source.getReservedQuantity()),
                "sourceProtectedQuantity", valueOrZero(source.getProtectedQuantity()),
                "sourceTransferableQuantity", valueOrZero(source.getTransferableQuantity()),
                "capturedAt", LocalDateTime.now().toString()
        ), "调拨明细快照保存失败"));
        return item;
    }

    private void revalidateAndReserve(
            TransferOrder order,
            TransferOrderItem item,
            Long operatorId
    ) {
        InventoryPair pair = lockInventoryPair(
                order.getSourceStoreId(),
                order.getTargetStoreId(),
                item.getProductId()
        );
        TransferSuggestionItemResponse sourceSuggestion;
        try {
            sourceSuggestion = transferSuggestionService.validateSourceAllocation(
                    order.getTargetStoreId(),
                    order.getSourceStoreId(),
                    item.getProductId(),
                    item.getRequestedQuantity(),
                    7,
                    DemandForecastMethod.MOVING_AVERAGE
            );
        } catch (BusinessException exception) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "审批时调拨条件已变化：" + exception.getMessage()
            );
        }
        int targetNeed = transferSuggestionService.currentTargetNeed(
                order.getTargetStoreId(),
                item.getProductId(),
                7,
                DemandForecastMethod.MOVING_AVERAGE
        );
        int committedIncoming = valueOrZero(
                transferOrderItemMapper.selectCommittedIncomingQuantity(
                        order.getTargetStoreId(),
                        item.getProductId(),
                        order.getId()
                )
        );
        item.setTargetShortageQuantity(targetNeed);
        int remainingTargetNeed = Math.max(0, targetNeed - committedIncoming);
        if (item.getRequestedQuantity() > remainingTargetNeed) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "审批时调入门店剩余缺口仅" + remainingTargetNeed + "件，不能重复或超量调拨"
            );
        }

        Inventory sourceInventory = pair.source();
        int current = valueOrZero(sourceInventory.getCurrentQuantity());
        int reserved = valueOrZero(sourceInventory.getReservedQuantity());
        int protectedQuantity = valueOrZero(sourceSuggestion.getProtectedQuantity());
        int freeAfterProtection = current - reserved - protectedQuantity;
        if (freeAfterProtection < item.getRequestedQuantity()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "审批并发校验失败：安全可调拨库存不足");
        }
        int beforeInTransit = valueOrZero(sourceInventory.getInTransitQuantity());
        int afterReserved = reserved + item.getRequestedQuantity();
        sourceInventory.setReservedQuantity(afterReserved);
        inventoryMapper.updateById(sourceInventory);

        Map<String, Object> transactionSnapshot = new LinkedHashMap<>();
        transactionSnapshot.put("transferOrderId", order.getId());
        transactionSnapshot.put("transferOrderItemId", item.getId());
        transactionSnapshot.put("sourceStoreId", order.getSourceStoreId());
        transactionSnapshot.put("targetStoreId", order.getTargetStoreId());
        transactionSnapshot.put("productId", item.getProductId());
        transactionSnapshot.put("reservedQuantity", item.getRequestedQuantity());
        transactionSnapshot.put("protectedQuantity", protectedQuantity);
        inventoryTransactionService.record(new InventoryTransactionCommand(
                order.getSourceStoreId(),
                item.getProductId(),
                InventoryTransactionType.TRANSFER_RESERVATION,
                current,
                0,
                current,
                beforeInTransit,
                0,
                beforeInTransit,
                reserved,
                item.getRequestedQuantity(),
                afterReserved,
                "TRANSFER_ORDER",
                order.getId(),
                operatorId,
                "TRANSFER_RESERVE:" + order.getId() + ":" + item.getId(),
                "调拨审批通过，预留调出库存",
                transactionSnapshot,
                LocalDateTime.now()
        ));

        item.setSourceCurrentQuantitySnapshot(current);
        item.setSourceReservedQuantitySnapshot(reserved);
        item.setSourceProtectedQuantity(protectedQuantity);
        item.setSourceTransferableQuantity(valueOrZero(sourceSuggestion.getTransferableQuantity()));
    }

    private InventoryPair lockInventoryPair(
            Long sourceStoreId,
            Long targetStoreId,
            Long productId
    ) {
        Long firstStoreId = Math.min(sourceStoreId, targetStoreId);
        Long secondStoreId = Math.max(sourceStoreId, targetStoreId);
        Inventory first = requireInventoryForUpdate(firstStoreId, productId);
        Inventory second = requireInventoryForUpdate(secondStoreId, productId);
        Inventory source = sourceStoreId.equals(firstStoreId) ? first : second;
        Inventory target = targetStoreId.equals(firstStoreId) ? first : second;
        return new InventoryPair(source, target);
    }

    private Inventory requireInventoryForUpdate(Long storeId, Long productId) {
        Inventory inventory = inventoryMapper.selectForUpdate(storeId, productId);
        if (inventory == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "门店商品库存记录不存在");
        }
        return inventory;
    }

    private void applyTotals(TransferOrder order, List<TransferOrderItem> items) {
        order.setTotalItems(items.size());
        order.setTotalQuantity(items.stream()
                .mapToInt(item -> valueOrZero(item.getRequestedQuantity()))
                .sum());
    }

    private void ensureNoDuplicateProducts(List<TransferOrderItemRequest> items) {
        Set<Long> productIds = new HashSet<>();
        for (TransferOrderItemRequest item : items) {
            if (!productIds.add(item.productId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "同一调拨单不能重复添加相同商品");
            }
        }
    }

    private void ensureOrderHasItems(Long orderId) {
        long count = transferOrderItemMapper.selectCount(
                new LambdaQueryWrapper<TransferOrderItem>()
                        .eq(TransferOrderItem::getTransferOrderId, orderId)
        );
        if (count <= 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "调拨单没有明细，不能提交");
        }
    }

    private TransferOrder requireOrderForUpdate(Long orderId) {
        TransferOrder order = transferOrderMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "调拨单不存在");
        }
        return order;
    }

    private void requireOwner(TransferOrder order, LoginUser loginUser) {
        if (!order.getCreatedBy().equals(loginUser.getUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能操作自己创建的调拨单");
        }
    }

    private void requireStatus(TransferOrder order, TransferOrderStatus expected) {
        if (!expected.name().equals(order.getStatus())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR,
                    "当前调拨单状态为" + order.getStatus() + "，不能执行该操作");
        }
    }

    private Store requireEnabledStore(Long storeId, String label) {
        Store store = storeMapper.selectById(storeId);
        if (store == null || !Boolean.TRUE.equals(store.getEnabled())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, label + "不存在或已停用");
        }
        return store;
    }

    private void insertLog(
            Long orderId,
            TransferActionType actionType,
            String fromStatus,
            String toStatus,
            Long operatorId,
            String comment
    ) {
        TransferActionLog log = new TransferActionLog();
        log.setTransferOrderId(orderId);
        log.setActionType(actionType.name());
        log.setFromStatus(fromStatus);
        log.setToStatus(toStatus);
        log.setOperatorId(operatorId);
        log.setComment(normalizeText(comment));
        transferActionLogMapper.insert(log);
    }

    private void enrichOrderHeader(TransferOrderListItemResponse header) {
        header.setStatusName(enumDisplayName(TransferOrderStatus.class, header.getStatus(), TransferOrderStatus::getDisplayName));
    }

    private void enrichActionLog(TransferActionLogResponse log) {
        log.setActionTypeName(enumDisplayName(TransferActionType.class, log.getActionType(), TransferActionType::getDisplayName));
    }

    private <E extends Enum<E>> String enumDisplayName(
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

    private String normalizeStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return TransferOrderStatus.valueOf(value.trim().toUpperCase(Locale.ROOT)).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "status仅支持 DRAFT、PENDING、APPROVED、REJECTED、IN_TRANSIT、COMPLETED、CANCELLED");
        }
    }

    private void validateDateRange(TransferOrderQuery query) {
        if (query.getStartDate() != null && query.getEndDate() != null
                && query.getStartDate().isAfter(query.getEndDate())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
    }

    private String generateTransferNo() {
        String time = LocalDateTime.now().format(ORDER_NO_TIME_FORMAT);
        String random = UUID.randomUUID().toString().replace("-", "")
                .substring(0, 6).toUpperCase(Locale.ROOT);
        return "TR-" + time + "-" + random;
    }

    private String writeJson(Map<String, ?> value, String errorMessage) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, errorMessage);
        }
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private int positiveOrDefault(Integer value, int defaultValue) {
        return value == null || value <= 0 ? defaultValue : value;
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private record InventoryPair(Inventory source, Inventory target) {
    }

    private BusinessException stateChanged() {
        return new BusinessException(ResultCode.BUSINESS_ERROR, "调拨单状态已变化，请刷新后重试");
    }
}
