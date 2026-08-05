package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.InventoryTransactionType;
import com.retailmind.server.common.enums.PurchaseOrderStatus;
import com.retailmind.server.common.enums.ReplenishmentPlanStatus;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.purchase.PurchaseExecutionRules;
import com.retailmind.server.domain.review.InventoryTransactionCommand;
import com.retailmind.server.domain.purchase.PurchaseReceiptDecision;
import com.retailmind.server.domain.purchase.PurchaseReceiptItemState;
import com.retailmind.server.dto.purchase.InboundRecordResponse;
import com.retailmind.server.dto.purchase.PurchaseCancelRequest;
import com.retailmind.server.dto.purchase.PurchaseConfirmRequest;
import com.retailmind.server.dto.purchase.PurchaseOrderCreationResponse;
import com.retailmind.server.dto.purchase.PurchaseOrderDetailResponse;
import com.retailmind.server.dto.purchase.PurchaseOrderItemResponse;
import com.retailmind.server.dto.purchase.PurchaseOrderListItemResponse;
import com.retailmind.server.dto.purchase.PurchaseOrderQuery;
import com.retailmind.server.dto.purchase.PurchaseReceiptResponse;
import com.retailmind.server.dto.purchase.PurchaseReceiveItemRequest;
import com.retailmind.server.dto.purchase.PurchaseReceiveRequest;
import com.retailmind.server.dto.purchase.PurchaseShipRequest;
import com.retailmind.server.entity.InboundRecord;
import com.retailmind.server.entity.Inventory;
import com.retailmind.server.entity.PurchaseOrder;
import com.retailmind.server.entity.PurchaseOrderItem;
import com.retailmind.server.entity.ReplenishmentItem;
import com.retailmind.server.entity.ReplenishmentPlan;
import com.retailmind.server.mapper.InboundRecordMapper;
import com.retailmind.server.mapper.InventoryMapper;
import com.retailmind.server.mapper.PurchaseOrderItemMapper;
import com.retailmind.server.mapper.PurchaseOrderMapper;
import com.retailmind.server.mapper.ReplenishmentItemMapper;
import com.retailmind.server.mapper.ReplenishmentPlanMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class PurchaseOrderService {

    private static final DateTimeFormatter ORDER_NO_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmssSSS");

    private final PurchaseOrderMapper purchaseOrderMapper;
    private final PurchaseOrderItemMapper purchaseOrderItemMapper;
    private final InboundRecordMapper inboundRecordMapper;
    private final ReplenishmentPlanMapper replenishmentPlanMapper;
    private final ReplenishmentItemMapper replenishmentItemMapper;
    private final InventoryMapper inventoryMapper;
    private final InventoryTransactionService inventoryTransactionService;
    private final PurchaseExecutionRules rules;
    private final BusinessEventPublisher businessEventPublisher;
    private final ObjectMapper objectMapper;

    public PageResponse<PurchaseOrderListItemResponse> queryOrders(
            PurchaseOrderQuery query,
            LoginUser loginUser
    ) {
        validateDateRange(query);
        String status = normalizeStatus(query.getStatus());
        Long planCreatedBy = "OPERATOR".equals(loginUser.getRoleCode())
                ? loginUser.getUserId()
                : null;
        Page<PurchaseOrderListItemResponse> page = new Page<>(query.getPage(), query.getSize());
        IPage<PurchaseOrderListItemResponse> result = purchaseOrderMapper.selectOrderPage(
                page,
                normalizeText(query.getKeyword()),
                query.getReplenishmentPlanId(),
                query.getStoreId(),
                query.getSupplierId(),
                status,
                planCreatedBy,
                query.getStartDate(),
                query.getEndDate()
        );
        result.getRecords().forEach(this::enrichHeader);
        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    public PurchaseOrderDetailResponse getOrderDetail(Long orderId, LoginUser loginUser) {
        PurchaseOrderListItemResponse header = purchaseOrderMapper.selectOrderHeader(orderId);
        if (header == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "采购单不存在");
        }
        requireReadable(header, loginUser);
        enrichHeader(header);
        List<PurchaseOrderItemResponse> items = purchaseOrderItemMapper.selectOrderItems(orderId);
        List<InboundRecordResponse> inboundRecords = inboundRecordMapper.selectOrderRecords(orderId);
        return new PurchaseOrderDetailResponse(header, items, inboundRecords);
    }

    @Transactional
    public PurchaseOrderCreationResponse createFromApprovedPlan(
            Long planId,
            LoginUser loginUser
    ) {
        ReplenishmentPlan plan = replenishmentPlanMapper.selectForUpdate(planId);
        if (plan == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "补货计划不存在");
        }
        if (!ReplenishmentPlanStatus.APPROVED.name().equals(plan.getStatus())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "只有已审批通过的补货计划才能生成采购单");
        }

        List<PurchaseOrder> existingOrders =
                purchaseOrderMapper.selectByReplenishmentPlanId(planId);
        if (!existingOrders.isEmpty()) {
            return buildCreationResponse(plan, existingOrders, true, loginUser);
        }

        List<ReplenishmentItem> approvedItems = replenishmentItemMapper.selectList(
                new LambdaQueryWrapper<ReplenishmentItem>()
                        .eq(ReplenishmentItem::getPlanId, planId)
                        .gt(ReplenishmentItem::getApprovedQuantity, 0)
                        .orderByAsc(ReplenishmentItem::getSupplierId)
                        .orderByAsc(ReplenishmentItem::getId)
        );
        if (approvedItems.isEmpty()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "补货计划没有可采购的已审批明细");
        }

        for (ReplenishmentItem item : approvedItems) {
            if (item.getSupplierId() == null) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "补货明细缺少供应商，不能生成采购单");
            }
        }

        Map<Long, List<ReplenishmentItem>> grouped = approvedItems.stream()
                .collect(Collectors.groupingBy(
                        ReplenishmentItem::getSupplierId,
                        LinkedHashMap::new,
                        Collectors.toList()
                ));

        List<PurchaseOrder> createdOrders = new ArrayList<>();
        for (Map.Entry<Long, List<ReplenishmentItem>> entry : grouped.entrySet()) {
            createdOrders.add(createSupplierOrder(
                    plan,
                    entry.getKey(),
                    entry.getValue(),
                    loginUser.getUserId()
            ));
        }
        return buildCreationResponse(plan, createdOrders, false, loginUser);
    }

    @Transactional
    public PurchaseOrderDetailResponse confirm(
            Long orderId,
            PurchaseConfirmRequest request,
            LoginUser loginUser
    ) {
        PurchaseOrder order = requireOrderForUpdate(orderId);
        rules.requireConfirmable(order.getStatus());
        if (request.expectedArrivalDate() != null
                && request.expectedArrivalDate().isBefore(LocalDate.now())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预计到货日期不能早于今天");
        }
        int affected = purchaseOrderMapper.confirmIfCreated(
                orderId,
                loginUser.getUserId(),
                request.supplierConfirmationNo().trim(),
                request.expectedArrivalDate(),
                normalizeText(request.remark()),
                LocalDateTime.now()
        );
        if (affected != 1) {
            throw stateChanged();
        }
        return getOrderDetail(orderId, loginUser);
    }

    @Transactional
    public PurchaseOrderDetailResponse ship(
            Long orderId,
            PurchaseShipRequest request,
            LoginUser loginUser
    ) {
        PurchaseOrder order = requireOrderForUpdate(orderId);
        rules.requireShippable(order.getStatus());

        int affected = purchaseOrderMapper.shipIfConfirmed(
                orderId,
                request.shipmentNo().trim(),
                normalizeText(request.remark()),
                LocalDateTime.now()
        );
        if (affected != 1) {
            throw stateChanged();
        }

        List<PurchaseOrderItem> items = purchaseOrderItemMapper.selectEntitiesForUpdate(orderId);
        items.sort(Comparator.comparing(PurchaseOrderItem::getProductId));
        if (items.isEmpty()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "采购单没有明细，不能发货");
        }
        for (PurchaseOrderItem item : items) {
            int quantity = positive(item.getOrderedQuantity(), "采购数量");
            Inventory inventory = requireInventoryForUpdate(order.getStoreId(), item.getProductId());
            int beforeCurrent = valueOrZero(inventory.getCurrentQuantity());
            int beforeInTransit = valueOrZero(inventory.getInTransitQuantity());
            int beforeReserved = valueOrZero(inventory.getReservedQuantity());
            int afterInTransit = beforeInTransit + quantity;
            inventory.setInTransitQuantity(afterInTransit);
            inventoryMapper.updateById(inventory);

            Map<String, Object> transactionSnapshot = new LinkedHashMap<>();
            transactionSnapshot.put("purchaseOrderId", orderId);
            transactionSnapshot.put("purchaseOrderItemId", item.getId());
            transactionSnapshot.put("shipmentNo", request.shipmentNo().trim());
            transactionSnapshot.put("quantity", quantity);
            transactionSnapshot.put("storeId", order.getStoreId());
            transactionSnapshot.put("productId", item.getProductId());
            inventoryTransactionService.record(new InventoryTransactionCommand(
                    order.getStoreId(),
                    item.getProductId(),
                    InventoryTransactionType.PURCHASE_IN_TRANSIT,
                    beforeCurrent,
                    0,
                    beforeCurrent,
                    beforeInTransit,
                    quantity,
                    afterInTransit,
                    beforeReserved,
                    0,
                    beforeReserved,
                    "PURCHASE_ORDER",
                    orderId,
                    loginUser.getUserId(),
                    "PURCHASE_SHIP:" + orderId + ":" + item.getId(),
                    "采购单发货，库存转为在途",
                    transactionSnapshot,
                    LocalDateTime.now()
            ));
        }
        int shippedItems = purchaseOrderItemMapper.markAllShipped(orderId);
        if (shippedItems != items.size()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "采购明细发货状态异常，请刷新后重试");
        }
        businessEventPublisher.publishPurchaseShipped(order);
        return getOrderDetail(orderId, loginUser);
    }

    @Transactional
    public PurchaseReceiptResponse receive(
            Long orderId,
            PurchaseReceiveRequest request,
            LoginUser loginUser
    ) {
        PurchaseOrder order = requireOrderForUpdate(orderId);
        String idempotencyKey = request.idempotencyKey().trim();
        InboundRecord existing = inboundRecordMapper.selectByIdempotencyKey(idempotencyKey);
        if (rules.shouldReuseInbound(
                orderId,
                existing == null ? null : existing.getPurchaseOrderId()
        )) {
            return new PurchaseReceiptResponse(
                    true,
                    findInboundResponse(orderId, idempotencyKey),
                    getOrderDetail(orderId, loginUser)
            );
        }
        rules.requireReceivable(order.getStatus());

        Map<Long, Integer> requestedByItemId = validateAndIndexReceiveItems(request.items());
        List<PurchaseOrderItem> orderItems = purchaseOrderItemMapper.selectEntitiesForUpdate(orderId);
        orderItems.sort(Comparator.comparing(PurchaseOrderItem::getProductId));
        if (orderItems.isEmpty()) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "采购单没有明细，不能入库");
        }

        Set<Long> actualItemIds = orderItems.stream()
                .map(PurchaseOrderItem::getId)
                .collect(Collectors.toSet());
        for (Long requestedItemId : requestedByItemId.keySet()) {
            if (!actualItemIds.contains(requestedItemId)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "到货明细不属于当前采购单");
            }
        }

        List<PurchaseReceiptItemState> states = orderItems.stream()
                .map(item -> new PurchaseReceiptItemState(
                        item.getId(),
                        valueOrZero(item.getOrderedQuantity()),
                        valueOrZero(item.getReceivedQuantity()),
                        requestedByItemId.getOrDefault(item.getId(), 0)
                ))
                .toList();
        PurchaseReceiptDecision decision = rules.decideReceipt(states);

        List<Map<String, Object>> detailSnapshot = new ArrayList<>();
        for (PurchaseOrderItem item : orderItems) {
            int receiptQuantity = requestedByItemId.getOrDefault(item.getId(), 0);
            if (receiptQuantity <= 0) {
                continue;
            }
            int remaining = valueOrZero(item.getShippedQuantity())
                    - valueOrZero(item.getReceivedQuantity());
            if (receiptQuantity > remaining) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "本次到货数量超过该商品剩余在途数量");
            }

            Inventory inventory = requireInventoryForUpdate(order.getStoreId(), item.getProductId());
            if (valueOrZero(inventory.getInTransitQuantity()) < receiptQuantity) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "系统在途库存不足，不能完成本次入库");
            }
            int beforeCurrent = valueOrZero(inventory.getCurrentQuantity());
            int beforeInTransit = valueOrZero(inventory.getInTransitQuantity());
            int beforeReserved = valueOrZero(inventory.getReservedQuantity());
            int afterInTransit = beforeInTransit - receiptQuantity;
            int afterCurrent = beforeCurrent + receiptQuantity;
            inventory.setInTransitQuantity(afterInTransit);
            inventory.setCurrentQuantity(afterCurrent);
            inventoryMapper.updateById(inventory);

            int beforeReceived = valueOrZero(item.getReceivedQuantity());
            item.setReceivedQuantity(beforeReceived + receiptQuantity);
            purchaseOrderItemMapper.updateById(item);

            Map<String, Object> detail = new LinkedHashMap<>();
            detail.put("purchaseOrderItemId", item.getId());
            detail.put("productId", item.getProductId());
            detail.put("receivedQuantity", receiptQuantity);
            detail.put("cumulativeReceivedQuantity", item.getReceivedQuantity());
            detail.put("remainingQuantity", valueOrZero(item.getOrderedQuantity()) - item.getReceivedQuantity());
            detail.put("beforeCurrentQuantity", beforeCurrent);
            detail.put("afterCurrentQuantity", inventory.getCurrentQuantity());
            detail.put("beforeInTransitQuantity", beforeInTransit);
            detail.put("afterInTransitQuantity", inventory.getInTransitQuantity());
            detailSnapshot.add(detail);

            Map<String, Object> transactionSnapshot = new LinkedHashMap<>();
            transactionSnapshot.put("purchaseOrderId", orderId);
            transactionSnapshot.put("purchaseOrderItemId", item.getId());
            transactionSnapshot.put("requestIdempotencyKey", idempotencyKey);
            transactionSnapshot.put("receiptQuantity", receiptQuantity);
            transactionSnapshot.put("cumulativeReceivedQuantity", item.getReceivedQuantity());
            transactionSnapshot.put("remainingQuantity",
                    valueOrZero(item.getOrderedQuantity()) - item.getReceivedQuantity());
            inventoryTransactionService.record(new InventoryTransactionCommand(
                    order.getStoreId(),
                    item.getProductId(),
                    InventoryTransactionType.PURCHASE_INBOUND,
                    beforeCurrent,
                    receiptQuantity,
                    afterCurrent,
                    beforeInTransit,
                    -receiptQuantity,
                    afterInTransit,
                    beforeReserved,
                    0,
                    beforeReserved,
                    "PURCHASE_ORDER",
                    orderId,
                    loginUser.getUserId(),
                    "PURCHASE_RECEIVE:" + idempotencyKey + ":" + item.getId(),
                    "采购到货入库",
                    transactionSnapshot,
                    LocalDateTime.now()
            ));
        }

        LocalDateTime now = LocalDateTime.now();
        int affected = purchaseOrderMapper.updateReceiptIfReceivable(
                orderId,
                decision.targetStatus().name(),
                decision.cumulativeReceivedTotal(),
                now
        );
        if (affected != 1) {
            throw stateChanged();
        }

        InboundRecord inbound = new InboundRecord();
        inbound.setInboundNo(generateInboundNo());
        inbound.setPurchaseOrderId(orderId);
        inbound.setIdempotencyKey(idempotencyKey);
        inbound.setTotalReceivedQuantity(decision.currentReceiptTotal());
        inbound.setReceivedBy(loginUser.getUserId());
        inbound.setRemark(normalizeText(request.remark()));
        inbound.setDetailJson(writeJson(detailSnapshot, "入库明细快照保存失败"));
        inbound.setReceivedAt(now);
        inboundRecordMapper.insert(inbound);
        businessEventPublisher.publishPurchaseReceived(
                order,
                decision.currentReceiptTotal()
        );

        return new PurchaseReceiptResponse(
                false,
                findInboundResponse(orderId, idempotencyKey),
                getOrderDetail(orderId, loginUser)
        );
    }

    @Transactional
    public PurchaseOrderDetailResponse cancel(
            Long orderId,
            PurchaseCancelRequest request,
            LoginUser loginUser
    ) {
        PurchaseOrder order = requireOrderForUpdate(orderId);
        rules.requireCancellable(order.getStatus());
        int affected = purchaseOrderMapper.cancelIfNotShipped(
                orderId,
                loginUser.getUserId(),
                normalizeText(request == null ? null : request.reason()),
                LocalDateTime.now()
        );
        if (affected != 1) {
            throw stateChanged();
        }
        return getOrderDetail(orderId, loginUser);
    }

    private PurchaseOrder createSupplierOrder(
            ReplenishmentPlan plan,
            Long supplierId,
            List<ReplenishmentItem> sourceItems,
            Long createdBy
    ) {
        PurchaseOrder order = new PurchaseOrder();
        order.setPurchaseNo(generatePurchaseNo());
        order.setReplenishmentPlanId(plan.getId());
        order.setStoreId(plan.getStoreId());
        order.setSupplierId(supplierId);
        order.setStatus(PurchaseOrderStatus.CREATED.name());
        order.setTotalItems(sourceItems.size());
        order.setTotalQuantity(0);
        order.setReceivedQuantity(0);
        order.setTotalAmount(BigDecimal.ZERO);
        order.setCreatedBy(createdBy);
        order.setRemark("由补货计划" + plan.getPlanNo() + "生成");
        purchaseOrderMapper.insert(order);

        int totalQuantity = 0;
        BigDecimal totalAmount = BigDecimal.ZERO;
        for (ReplenishmentItem source : sourceItems) {
            int approvedQuantity = positive(source.getApprovedQuantity(), "审批数量");
            BigDecimal unitPrice = source.getUnitPurchasePrice() == null
                    ? BigDecimal.ZERO
                    : source.getUnitPurchasePrice();
            BigDecimal lineAmount = unitPrice
                    .multiply(BigDecimal.valueOf(approvedQuantity))
                    .setScale(2, RoundingMode.HALF_UP);

            PurchaseOrderItem item = new PurchaseOrderItem();
            item.setPurchaseOrderId(order.getId());
            item.setReplenishmentItemId(source.getId());
            item.setProductId(source.getProductId());
            item.setOrderedQuantity(approvedQuantity);
            item.setShippedQuantity(0);
            item.setReceivedQuantity(0);
            item.setUnitPurchasePrice(unitPrice);
            item.setLineAmount(lineAmount);

            Map<String, Object> snapshot = new LinkedHashMap<>();
            snapshot.put("replenishmentPlanId", plan.getId());
            snapshot.put("replenishmentItemId", source.getId());
            snapshot.put("productId", source.getProductId());
            snapshot.put("supplierId", source.getSupplierId());
            snapshot.put("suggestedQuantity", source.getSuggestedQuantity());
            snapshot.put("requestedQuantity", source.getRequestedQuantity());
            snapshot.put("approvedQuantity", source.getApprovedQuantity());
            snapshot.put("unitPurchasePrice", unitPrice);
            snapshot.put("sourceCalcSnapshot", source.getCalcSnapshot());
            snapshot.put("capturedAt", LocalDateTime.now().toString());
            item.setSourceSnapshot(writeJson(snapshot, "采购来源快照保存失败"));
            purchaseOrderItemMapper.insert(item);

            totalQuantity += approvedQuantity;
            totalAmount = totalAmount.add(lineAmount);
        }
        order.setTotalQuantity(totalQuantity);
        order.setTotalAmount(totalAmount.setScale(2, RoundingMode.HALF_UP));
        purchaseOrderMapper.updateById(order);
        return order;
    }

    private PurchaseOrderCreationResponse buildCreationResponse(
            ReplenishmentPlan plan,
            List<PurchaseOrder> orders,
            boolean reused,
            LoginUser loginUser
    ) {
        List<PurchaseOrderDetailResponse> details = orders.stream()
                .map(order -> getOrderDetail(order.getId(), loginUser))
                .toList();
        return new PurchaseOrderCreationResponse(
                plan.getId(),
                plan.getPlanNo(),
                reused,
                details
        );
    }

    private PurchaseOrder requireOrderForUpdate(Long orderId) {
        PurchaseOrder order = purchaseOrderMapper.selectForUpdate(orderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "采购单不存在");
        }
        return order;
    }

    private Inventory requireInventoryForUpdate(Long storeId, Long productId) {
        Inventory inventory = inventoryMapper.selectForUpdate(storeId, productId);
        if (inventory == null) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "门店商品库存记录不存在");
        }
        return inventory;
    }

    private Map<Long, Integer> validateAndIndexReceiveItems(
            List<PurchaseReceiveItemRequest> items
    ) {
        Map<Long, Integer> result = new HashMap<>();
        Set<Long> seen = new HashSet<>();
        for (PurchaseReceiveItemRequest item : items) {
            if (!seen.add(item.purchaseOrderItemId())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "同一采购明细不能在一次入库请求中重复出现");
            }
            result.put(item.purchaseOrderItemId(), item.receivedQuantity());
        }
        return result;
    }

    private InboundRecordResponse findInboundResponse(Long orderId, String idempotencyKey) {
        return inboundRecordMapper.selectOrderRecords(orderId).stream()
                .filter(record -> idempotencyKey.equals(record.getIdempotencyKey()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        ResultCode.INTERNAL_SERVER_ERROR,
                        "入库记录读取失败"
                ));
    }

    private void requireReadable(PurchaseOrderListItemResponse header, LoginUser loginUser) {
        if ("OPERATOR".equals(loginUser.getRoleCode())
                && !loginUser.getUserId().equals(header.getPlanCreatedBy())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只能查看由自己补货计划生成的采购单");
        }
    }

    private void enrichHeader(PurchaseOrderListItemResponse header) {
        try {
            header.setStatusName(PurchaseOrderStatus.valueOf(header.getStatus()).getDisplayName());
        } catch (IllegalArgumentException ex) {
            header.setStatusName(header.getStatus());
        }
    }

    private String normalizeStatus(String status) {
        if (!StringUtils.hasText(status)) {
            return null;
        }
        String normalized = status.trim().toUpperCase(Locale.ROOT);
        try {
            return PurchaseOrderStatus.valueOf(normalized).name();
        } catch (IllegalArgumentException ex) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "采购单状态不合法");
        }
    }

    private void validateDateRange(PurchaseOrderQuery query) {
        if (query.getStartDate() != null
                && query.getEndDate() != null
                && query.getStartDate().isAfter(query.getEndDate())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
    }

    private String generatePurchaseNo() {
        return "PO-" + LocalDateTime.now().format(ORDER_NO_TIME_FORMAT)
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }

    private String generateInboundNo() {
        return "IN-" + LocalDateTime.now().format(ORDER_NO_TIME_FORMAT)
                + "-" + UUID.randomUUID().toString().substring(0, 6).toUpperCase(Locale.ROOT);
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private int positive(Integer value, String fieldName) {
        if (value == null || value <= 0) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, fieldName + "必须大于0");
        }
        return value;
    }

    private String writeJson(Object value, String errorMessage) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException ex) {
            throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, errorMessage);
        }
    }

    private BusinessException stateChanged() {
        return new BusinessException(ResultCode.BUSINESS_ERROR, "采购单状态已变化，请刷新后重试");
    }
}
