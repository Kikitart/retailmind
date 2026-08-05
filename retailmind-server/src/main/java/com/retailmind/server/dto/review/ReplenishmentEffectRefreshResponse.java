package com.retailmind.server.dto.review;

import java.util.List;

public record ReplenishmentEffectRefreshResponse(
        Long replenishmentPlanId,
        String replenishmentPlanNo,
        int refreshedItems,
        int completedItems,
        int stillShortageItems,
        int overstockItems,
        List<ReplenishmentEffectResponse> effects
) {
}
