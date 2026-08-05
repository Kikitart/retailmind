package com.retailmind.server.domain.inventory;

import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;

public record InventoryRiskDiagnosisResult(
        InventoryRiskType riskType,
        InventoryRiskSeverity severity,
        int expectedStockAtHorizon,
        int overstockThresholdDays,
        String riskReason,
        String suggestedAction
) {
}
