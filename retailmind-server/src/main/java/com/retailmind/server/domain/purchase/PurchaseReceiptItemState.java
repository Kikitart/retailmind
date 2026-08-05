package com.retailmind.server.domain.purchase;

public record PurchaseReceiptItemState(
        Long orderItemId,
        int orderedQuantity,
        int alreadyReceivedQuantity,
        int currentReceiptQuantity
) {
}
