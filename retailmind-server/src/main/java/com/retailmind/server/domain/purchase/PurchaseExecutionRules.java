package com.retailmind.server.domain.purchase;

import com.retailmind.server.common.enums.PurchaseOrderStatus;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.exception.BusinessException;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class PurchaseExecutionRules {

    public void requireConfirmable(String status) {
        requireStatus(status, PurchaseOrderStatus.CREATED, "只有待供应商确认的采购单可以确认");
    }

    public void requireShippable(String status) {
        requireStatus(status, PurchaseOrderStatus.CONFIRMED, "只有供应商已确认的采购单可以发货");
    }

    public void requireReceivable(String status) {
        if (!PurchaseOrderStatus.SHIPPED.name().equals(status)
                && !PurchaseOrderStatus.PARTIALLY_RECEIVED.name().equals(status)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "只有已发货或部分到货的采购单可以入库");
        }
    }

    public void requireCancellable(String status) {
        if (!PurchaseOrderStatus.CREATED.name().equals(status)
                && !PurchaseOrderStatus.CONFIRMED.name().equals(status)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "只有待确认或已确认但未发货的采购单可以取消");
        }
    }

    public boolean shouldReuseInbound(Long requestedOrderId, Long existingOrderId) {
        if (existingOrderId == null) {
            return false;
        }
        if (!existingOrderId.equals(requestedOrderId)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "该幂等请求号已被其他采购单使用");
        }
        return true;
    }

    public PurchaseReceiptDecision decideReceipt(List<PurchaseReceiptItemState> items) {
        if (items == null || items.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "到货明细不能为空");
        }

        int currentReceiptTotal = 0;
        int cumulativeReceivedTotal = 0;
        int orderedTotal = 0;
        for (PurchaseReceiptItemState item : items) {
            if (item.orderedQuantity() <= 0) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "采购数量必须大于0");
            }
            if (item.alreadyReceivedQuantity() < 0
                    || item.alreadyReceivedQuantity() > item.orderedQuantity()) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "采购明细历史到货数量不合法");
            }
            int remaining = item.orderedQuantity() - item.alreadyReceivedQuantity();
            if (item.currentReceiptQuantity() < 0) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "本次到货数量不能小于0");
            }
            if (item.currentReceiptQuantity() > remaining) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "本次到货数量超过剩余可收数量");
            }
            currentReceiptTotal += item.currentReceiptQuantity();
            cumulativeReceivedTotal += item.alreadyReceivedQuantity() + item.currentReceiptQuantity();
            orderedTotal += item.orderedQuantity();
        }

        if (currentReceiptTotal <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "本次到货总数量必须大于0");
        }

        int remainingTotal = orderedTotal - cumulativeReceivedTotal;
        PurchaseOrderStatus targetStatus = remainingTotal == 0
                ? PurchaseOrderStatus.RECEIVED
                : PurchaseOrderStatus.PARTIALLY_RECEIVED;
        return new PurchaseReceiptDecision(
                currentReceiptTotal,
                cumulativeReceivedTotal,
                remainingTotal,
                targetStatus
        );
    }

    private void requireStatus(String actual, PurchaseOrderStatus expected, String message) {
        if (!expected.name().equals(actual)) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, message);
        }
    }
}
