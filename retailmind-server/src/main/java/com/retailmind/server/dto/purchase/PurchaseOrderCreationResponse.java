package com.retailmind.server.dto.purchase;

import java.util.List;

public record PurchaseOrderCreationResponse(
        Long replenishmentPlanId,
        String replenishmentPlanNo,
        boolean reusedExistingOrders,
        List<PurchaseOrderDetailResponse> purchaseOrders
) {
}
