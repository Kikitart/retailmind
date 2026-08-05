package com.retailmind.server.common.enums;

public enum DecisionAllocationStatus {

    FULL("全部满足"),
    PARTIAL("部分满足"),
    UNFUNDED("预算未覆盖");

    private final String displayName;

    DecisionAllocationStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
