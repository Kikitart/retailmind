package com.retailmind.server.common.enums;

public enum SalesTrendDirection {

    RISING("上升"),
    STABLE("平稳"),
    FALLING("下降"),
    NO_SALES("无销量");

    private final String displayName;

    SalesTrendDirection(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
