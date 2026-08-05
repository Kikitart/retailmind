package com.retailmind.server.common.enums;

public enum DemandForecastMethod {

    MOVING_AVERAGE("移动平均"),
    WEIGHTED_MOVING_AVERAGE("加权移动平均");

    private final String displayName;

    DemandForecastMethod(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
