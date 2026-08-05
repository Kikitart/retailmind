package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.InventoryTransactionType;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.review.InventoryTransactionCommand;
import com.retailmind.server.domain.review.InventoryTransactionRules;
import com.retailmind.server.dto.transaction.InventoryTransactionQuery;
import com.retailmind.server.dto.transaction.InventoryTransactionResponse;
import com.retailmind.server.dto.transaction.ManualInventoryAdjustmentRequest;
import com.retailmind.server.entity.Inventory;
import com.retailmind.server.entity.InventoryTransaction;
import com.retailmind.server.mapper.InventoryMapper;
import com.retailmind.server.mapper.InventoryTransactionMapper;
import com.retailmind.server.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class InventoryTransactionService {

    private static final DateTimeFormatter TRANSACTION_NO_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmssSSS");

    private final InventoryTransactionMapper inventoryTransactionMapper;
    private final InventoryMapper inventoryMapper;
    private final InventoryTransactionRules rules;
    private final ObjectMapper objectMapper;

    public PageResponse<InventoryTransactionResponse> queryTransactions(
            InventoryTransactionQuery query
    ) {
        validateDateRange(query);
        String transactionType = normalizeTransactionType(query.getTransactionType());
        Page<InventoryTransactionResponse> page = new Page<>(query.getPage(), query.getSize());
        IPage<InventoryTransactionResponse> result =
                inventoryTransactionMapper.selectTransactionPage(
                        page,
                        query.getStoreId(),
                        query.getProductId(),
                        transactionType,
                        normalizeUpperText(query.getBusinessType()),
                        query.getBusinessId(),
                        normalizeText(query.getKeyword()),
                        query.getStartDate(),
                        query.getEndDate()
                );
        result.getRecords().forEach(this::enrichTypeName);
        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    public InventoryTransactionResponse getTransaction(Long id) {
        InventoryTransactionResponse response =
                inventoryTransactionMapper.selectTransactionDetail(id);
        if (response == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "库存流水不存在");
        }
        enrichTypeName(response);
        return response;
    }

    @Transactional
    public InventoryTransactionResponse manualAdjustment(
            ManualInventoryAdjustmentRequest request,
            LoginUser loginUser
    ) {
        if (request.changeQuantity() == 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "changeQuantity不能为0");
        }
        String idempotencyKey = "MANUAL_ADJUSTMENT:" + request.idempotencyKey().trim();
        InventoryTransaction existing =
                inventoryTransactionMapper.selectByIdempotencyKey(idempotencyKey);
        if (existing != null) {
            verifyManualAdjustmentReuse(existing, request);
            return getTransaction(existing.getId());
        }

        Inventory inventory = inventoryMapper.selectForUpdate(
                request.storeId(),
                request.productId()
        );
        if (inventory == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "门店商品库存记录不存在");
        }

        int beforeCurrent = valueOrZero(inventory.getCurrentQuantity());
        int beforeInTransit = valueOrZero(inventory.getInTransitQuantity());
        int beforeReserved = valueOrZero(inventory.getReservedQuantity());
        int afterCurrent = beforeCurrent + request.changeQuantity();
        if (afterCurrent < 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "调整后当前库存不能小于0");
        }

        inventory.setCurrentQuantity(afterCurrent);
        inventoryMapper.updateById(inventory);

        Map<String, Object> snapshot = new LinkedHashMap<>();
        snapshot.put("storeId", request.storeId());
        snapshot.put("productId", request.productId());
        snapshot.put("beforeCurrentQuantity", beforeCurrent);
        snapshot.put("changeQuantity", request.changeQuantity());
        snapshot.put("afterCurrentQuantity", afterCurrent);
        snapshot.put("reason", request.reason().trim());
        snapshot.put("adjustedBy", loginUser.getUserId());
        snapshot.put("adjustedAt", LocalDateTime.now().toString());

        InventoryTransaction entity = record(new InventoryTransactionCommand(
                request.storeId(),
                request.productId(),
                InventoryTransactionType.MANUAL_ADJUSTMENT,
                beforeCurrent,
                request.changeQuantity(),
                afterCurrent,
                beforeInTransit,
                0,
                beforeInTransit,
                beforeReserved,
                0,
                beforeReserved,
                "MANUAL_ADJUSTMENT",
                null,
                loginUser.getUserId(),
                idempotencyKey,
                request.reason().trim(),
                snapshot,
                LocalDateTime.now()
        ));
        return getTransaction(entity.getId());
    }

    public InventoryTransaction record(InventoryTransactionCommand command) {
        try {
            rules.validate(command);
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, exception.getMessage());
        }

        InventoryTransaction existing =
                inventoryTransactionMapper.selectByIdempotencyKey(command.idempotencyKey());
        if (existing != null) {
            return existing;
        }

        InventoryTransaction entity = new InventoryTransaction();
        entity.setTransactionNo(generateTransactionNo());
        entity.setStoreId(command.storeId());
        entity.setProductId(command.productId());
        entity.setTransactionType(command.transactionType().name());
        entity.setBeforeQuantity(command.beforeQuantity());
        entity.setChangeQuantity(command.changeQuantity());
        entity.setAfterQuantity(command.afterQuantity());
        entity.setBeforeInTransitQuantity(command.beforeInTransitQuantity());
        entity.setInTransitChangeQuantity(command.inTransitChangeQuantity());
        entity.setAfterInTransitQuantity(command.afterInTransitQuantity());
        entity.setBeforeReservedQuantity(command.beforeReservedQuantity());
        entity.setReservedChangeQuantity(command.reservedChangeQuantity());
        entity.setAfterReservedQuantity(command.afterReservedQuantity());
        entity.setBusinessType(command.businessType().trim().toUpperCase(Locale.ROOT));
        entity.setBusinessId(command.businessId());
        entity.setOperatorId(command.operatorId());
        entity.setIdempotencyKey(command.idempotencyKey());
        entity.setRemark(normalizeText(command.remark()));
        entity.setSnapshotJson(writeJson(command.snapshot()));
        entity.setOccurredAt(command.occurredAt() == null
                ? LocalDateTime.now()
                : command.occurredAt());
        inventoryTransactionMapper.insert(entity);
        return entity;
    }

    private void verifyManualAdjustmentReuse(
            InventoryTransaction existing,
            ManualInventoryAdjustmentRequest request
    ) {
        boolean sameRequest = InventoryTransactionType.MANUAL_ADJUSTMENT.name()
                .equals(existing.getTransactionType())
                && request.storeId().equals(existing.getStoreId())
                && request.productId().equals(existing.getProductId())
                && request.changeQuantity().equals(existing.getChangeQuantity());
        if (!sameRequest) {
            throw new BusinessException(
                    ResultCode.BUSINESS_ERROR,
                    "该幂等号已用于其他库存调整请求"
            );
        }
    }

    private void enrichTypeName(InventoryTransactionResponse response) {
        try {
            response.setTransactionTypeName(
                    InventoryTransactionType.valueOf(response.getTransactionType())
                            .getDisplayName()
            );
        } catch (RuntimeException exception) {
            response.setTransactionTypeName(response.getTransactionType());
        }
    }

    private String normalizeTransactionType(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return InventoryTransactionType.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            ).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "transactionType不合法"
            );
        }
    }

    private void validateDateRange(InventoryTransactionQuery query) {
        if (query.getStartDate() != null
                && query.getEndDate() != null
                && query.getStartDate().isAfter(query.getEndDate())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
    }

    private String generateTransactionNo() {
        return "IT-" + LocalDateTime.now().format(TRANSACTION_NO_TIME_FORMAT)
                + "-" + UUID.randomUUID().toString()
                .replace("-", "")
                .substring(0, 6)
                .toUpperCase(Locale.ROOT);
    }

    private String writeJson(Object value) {
        if (value == null) {
            return null;
        }
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new BusinessException(ResultCode.INTERNAL_SERVER_ERROR, "库存流水快照保存失败");
        }
    }

    private String normalizeText(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private String normalizeUpperText(String value) {
        String normalized = normalizeText(value);
        return normalized == null ? null : normalized.toUpperCase(Locale.ROOT);
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }
}
