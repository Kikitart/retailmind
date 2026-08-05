package com.retailmind.server.dto.purchase;

public record PurchaseReceiptResponse(
        boolean reusedExistingRequest,
        InboundRecordResponse inboundRecord,
        PurchaseOrderDetailResponse purchaseOrder
) {
}
