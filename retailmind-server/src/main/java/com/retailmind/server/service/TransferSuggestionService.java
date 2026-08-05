package com.retailmind.server.service;

import com.retailmind.server.common.enums.DemandForecastMethod;
import com.retailmind.server.common.enums.InventoryRiskType;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.domain.transfer.TransferAllocation;
import com.retailmind.server.domain.transfer.TransferSourceCandidate;
import com.retailmind.server.domain.transfer.TransferSuggestionAllocator;
import com.retailmind.server.domain.transfer.TransferSuggestionPlan;
import com.retailmind.server.dto.inventory.InventoryRiskDetailResponse;
import com.retailmind.server.dto.inventory.InventoryRiskItemResponse;
import com.retailmind.server.dto.transfer.TransferSourceCandidateRow;
import com.retailmind.server.dto.transfer.TransferSuggestionItemResponse;
import com.retailmind.server.dto.transfer.TransferSuggestionResponse;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.StoreMapper;
import com.retailmind.server.mapper.TransferSuggestionMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TransferSuggestionService {

    private static final int DEFAULT_HORIZON_DAYS = 7;
    private static final DemandForecastMethod DEFAULT_METHOD =
            DemandForecastMethod.MOVING_AVERAGE;

    private final TransferSuggestionMapper transferSuggestionMapper;
    private final StoreMapper storeMapper;
    private final ProductMapper productMapper;
    private final InventoryRiskService inventoryRiskService;
    private final TransferSuggestionAllocator transferSuggestionAllocator;

    public TransferSuggestionResponse suggest(
            Long targetStoreId,
            Long productId,
            Integer requestedQuantity,
            Integer horizonDaysValue,
            String forecastMethodValue
    ) {
        if (requestedQuantity == null || requestedQuantity <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "需求数量必须大于0");
        }
        Store targetStore = requireEnabledStore(targetStoreId, "调入门店");
        Product product = productMapper.selectById(productId);
        if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "商品不存在或已停用");
        }

        int horizonDays = resolveHorizonDays(horizonDaysValue);
        DemandForecastMethod method = parseForecastMethod(forecastMethodValue);
        InventoryRiskDetailResponse targetRisk = inventoryRiskService.getRiskDetail(
                targetStoreId,
                productId,
                horizonDays,
                method.name()
        );
        int targetNeed = valueOrZero(targetRisk.item().getFinalReplenishmentQuantity());
        if (targetNeed <= 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "调入门店当前不存在可执行的补货缺口"
            );
        }
        if (requestedQuantity > targetNeed) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "需求数量不能超过调入门店当前缺口" + targetNeed + "件"
            );
        }
        int packSize = positiveOrDefault(targetRisk.item().getPackSize(), 1);

        List<TransferSourceCandidate> candidates = buildCandidates(
                targetStore,
                productId,
                horizonDays,
                method,
                packSize
        );
        TransferSuggestionPlan plan = transferSuggestionAllocator.allocate(
                requestedQuantity,
                packSize,
                candidates
        );

        List<TransferSuggestionItemResponse> allocations = plan.allocations().stream()
                .map(this::toResponse)
                .toList();

        return new TransferSuggestionResponse(
                targetStore.getId(),
                targetStore.getStoreName(),
                product.getId(),
                product.getProductCode(),
                product.getProductName(),
                horizonDays,
                method.name(),
                plan.requestedQuantity(),
                targetNeed,
                plan.totalTransferableQuantity(),
                plan.allocatedQuantity(),
                plan.unmetQuantity(),
                packSize,
                allocations,
                "仅使用调出后仍保持安全库存的门店；同城优先，积压/无销量门店优先；数量按整箱向下取整"
        );
    }

    public TransferSuggestionItemResponse validateSourceAllocation(
            Long targetStoreId,
            Long sourceStoreId,
            Long productId,
            int requestedQuantity,
            int horizonDays,
            DemandForecastMethod method
    ) {
        if (requestedQuantity <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "调拨数量必须大于0");
        }
        Store targetStore = requireEnabledStore(targetStoreId, "调入门店");
        requireEnabledStore(sourceStoreId, "调出门店");
        Product product = productMapper.selectById(productId);
        if (product == null || !Boolean.TRUE.equals(product.getEnabled())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "商品不存在或已停用");
        }
        InventoryRiskDetailResponse targetRisk = inventoryRiskService.getRiskDetail(
                targetStoreId,
                productId,
                horizonDays,
                method.name()
        );
        int targetNeed = valueOrZero(targetRisk.item().getFinalReplenishmentQuantity());
        if (targetNeed <= 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "调入门店当前不存在可执行的补货缺口"
            );
        }
        if (requestedQuantity > targetNeed) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "调拨数量不能超过调入门店当前缺口" + targetNeed + "件"
            );
        }
        int packSize = positiveOrDefault(targetRisk.item().getPackSize(), 1);
        if (requestedQuantity % packSize != 0) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "调拨数量必须是整箱数量" + packSize + "的整数倍"
            );
        }
        TransferSourceCandidate candidate = buildCandidates(
                targetStore,
                productId,
                horizonDays,
                method,
                packSize
        ).stream()
                .filter(item -> sourceStoreId.equals(item.sourceStoreId()))
                .findFirst()
                .orElseThrow(() -> new BusinessException(
                        ResultCode.BAD_REQUEST,
                        "指定调出门店没有安全可调拨库存"
                ));
        if (candidate.transferableQuantity() < requestedQuantity) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "指定调出门店最多可安全调拨"
                            + candidate.transferableQuantity()
                            + "件"
            );
        }
        return toResponse(new TransferAllocation(
                candidate.sourceStoreId(),
                candidate.sourceStoreName(),
                candidate.sourceCity(),
                candidate.sameCity(),
                candidate.sourceRiskType(),
                candidate.currentQuantity(),
                candidate.reservedQuantity(),
                candidate.protectedQuantity(),
                candidate.transferableQuantity(),
                requestedQuantity,
                packSize,
                "指定调出门店校验通过；" + candidate.protectionReason()
        ));
    }

    public int currentTargetNeed(
            Long targetStoreId,
            Long productId,
            int horizonDays,
            DemandForecastMethod method
    ) {
        InventoryRiskDetailResponse targetRisk = inventoryRiskService.getRiskDetail(
                targetStoreId,
                productId,
                horizonDays,
                method.name()
        );
        return valueOrZero(targetRisk.item().getFinalReplenishmentQuantity());
    }

    public TransferSuggestionPlan suggestPlan(
            Long targetStoreId,
            Long productId,
            int requestedQuantity,
            int horizonDays,
            DemandForecastMethod method
    ) {
        TransferSuggestionResponse response = suggest(
                targetStoreId,
                productId,
                requestedQuantity,
                horizonDays,
                method.name()
        );
        List<TransferAllocation> allocations = response.allocations().stream()
                .map(item -> new TransferAllocation(
                        item.getSourceStoreId(),
                        item.getSourceStoreName(),
                        item.getSourceCity(),
                        Boolean.TRUE.equals(item.getSameCity()),
                        InventoryRiskType.valueOf(item.getSourceRiskType()),
                        valueOrZero(item.getCurrentQuantity()),
                        valueOrZero(item.getReservedQuantity()),
                        valueOrZero(item.getProtectedQuantity()),
                        valueOrZero(item.getTransferableQuantity()),
                        valueOrZero(item.getAllocatedQuantity()),
                        positiveOrDefault(item.getPackSize(), 1),
                        item.getAllocationReason()
                ))
                .toList();
        return new TransferSuggestionPlan(
                response.requestedQuantity(),
                response.totalTransferableQuantity(),
                response.allocatedQuantity(),
                response.unmetQuantity(),
                allocations
        );
    }

    private List<TransferSourceCandidate> buildCandidates(
            Store targetStore,
            Long productId,
            int horizonDays,
            DemandForecastMethod method,
            int packSize
    ) {
        List<TransferSourceCandidate> candidates = new ArrayList<>();
        for (TransferSourceCandidateRow row : transferSuggestionMapper.selectSourceCandidates(
                targetStore.getId(),
                productId
        )) {
            InventoryRiskDetailResponse sourceRisk;
            try {
                sourceRisk = inventoryRiskService.getRiskDetail(
                        row.getStoreId(),
                        productId,
                        horizonDays,
                        method.name()
                );
            } catch (BusinessException exception) {
                continue;
            }
            InventoryRiskItemResponse sourceItem = sourceRisk.item();
            if (!isSafeSourceRisk(sourceItem.getRiskType())) {
                continue;
            }

            int currentQuantity = valueOrZero(row.getCurrentQuantity());
            int reservedQuantity = valueOrZero(row.getReservedQuantity());
            int immediateAvailable = Math.max(0, currentQuantity - reservedQuantity);
            int protectedQuantity = sourceRisk.expectedDemand() == null
                    ? 0
                    : sourceRisk.expectedDemand()
                    .setScale(0, RoundingMode.CEILING)
                    .intValue();
            int transferableQuantity = roundDown(
                    Math.max(0, immediateAvailable - protectedQuantity),
                    packSize
            );
            if (transferableQuantity <= 0) {
                continue;
            }

            boolean sameCity = Objects.equals(
                    normalizeCity(targetStore.getCity()),
                    normalizeCity(row.getCity())
            );
            candidates.add(new TransferSourceCandidate(
                    row.getStoreId(),
                    row.getStoreName(),
                    row.getCity(),
                    sameCity,
                    sourceItem.getRiskType(),
                    currentQuantity,
                    reservedQuantity,
                    protectedQuantity,
                    transferableQuantity,
                    packSize,
                    "保护量按调出门店预测日均销量×max(方案预测周期, 交货周期+安全库存天数)计算"
            ));
        }
        return candidates;
    }

    private TransferSuggestionItemResponse toResponse(TransferAllocation allocation) {
        return TransferSuggestionItemResponse.builder()
                .sourceStoreId(allocation.sourceStoreId())
                .sourceStoreName(allocation.sourceStoreName())
                .sourceCity(allocation.sourceCity())
                .sameCity(allocation.sameCity())
                .sourceRiskType(allocation.sourceRiskType().name())
                .sourceRiskTypeName(allocation.sourceRiskType().getDisplayName())
                .currentQuantity(allocation.currentQuantity())
                .reservedQuantity(allocation.reservedQuantity())
                .protectedQuantity(allocation.protectedQuantity())
                .transferableQuantity(allocation.transferableQuantity())
                .allocatedQuantity(allocation.allocatedQuantity())
                .packSize(allocation.packSize())
                .allocationReason(allocation.allocationReason())
                .build();
    }

    private Store requireEnabledStore(Long storeId, String label) {
        Store store = storeMapper.selectById(storeId);
        if (store == null || !Boolean.TRUE.equals(store.getEnabled())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, label + "不存在或已停用");
        }
        return store;
    }

    private boolean isSafeSourceRisk(InventoryRiskType riskType) {
        return riskType == InventoryRiskType.OVERSTOCK
                || riskType == InventoryRiskType.NO_SALES
                || riskType == InventoryRiskType.NORMAL;
    }

    private DemandForecastMethod parseForecastMethod(String value) {
        if (!StringUtils.hasText(value)) {
            return DEFAULT_METHOD;
        }
        try {
            return DemandForecastMethod.valueOf(value.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(
                    ResultCode.BAD_REQUEST,
                    "forecastMethod仅支持 MOVING_AVERAGE、WEIGHTED_MOVING_AVERAGE"
            );
        }
    }

    private int resolveHorizonDays(Integer value) {
        int horizonDays = value == null ? DEFAULT_HORIZON_DAYS : value;
        if (horizonDays != 7 && horizonDays != 14) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "预测周期仅支持7或14天");
        }
        return horizonDays;
    }

    private String normalizeCity(String value) {
        return StringUtils.hasText(value) ? value.trim().toLowerCase(Locale.ROOT) : null;
    }

    private int roundDown(int quantity, int packSize) {
        int normalizedPackSize = positiveOrDefault(packSize, 1);
        return Math.max(0, quantity) / normalizedPackSize * normalizedPackSize;
    }

    private int positiveOrDefault(Integer value, int defaultValue) {
        return value == null || value <= 0 ? defaultValue : value;
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }
}
