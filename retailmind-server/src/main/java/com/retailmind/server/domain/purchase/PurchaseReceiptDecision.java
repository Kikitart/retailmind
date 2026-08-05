package com.retailmind.server.domain.purchase;

import com.retailmind.server.common.enums.PurchaseOrderStatus;

public record PurchaseReceiptDecision(
        int currentReceiptTotal,
        int cumulativeReceivedTotal,
        int remainingTotal,
        PurchaseOrderStatus targetStatus
) {
}
