package com.retailmind.server.common.enums;

public enum InventoryRiskType {

    STOCKOUT("即将缺货"),
    LOW_STOCK("库存偏低"),
    NORMAL("库存正常"),
    OVERSTOCK("库存积压"),
    NO_SALES("无销量");

    private final String displayName;

    InventoryRiskType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
