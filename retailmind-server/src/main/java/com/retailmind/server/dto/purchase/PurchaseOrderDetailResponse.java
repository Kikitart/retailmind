package com.retailmind.server.dto.purchase;

import java.util.List;

public record PurchaseOrderDetailResponse(
        PurchaseOrderListItemResponse order,
        List<PurchaseOrderItemResponse> items,
        List<InboundRecordResponse> inboundRecords
) {
}
