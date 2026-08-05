package com.retailmind.server.common.enums;

public enum InventoryRiskSeverity {

    HIGH("高"),
    MEDIUM("中"),
    LOW("低");

    private final String displayName;

    InventoryRiskSeverity(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
