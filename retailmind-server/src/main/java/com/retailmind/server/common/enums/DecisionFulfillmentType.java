package com.retailmind.server.common.enums;

public enum DecisionFulfillmentType {

    PURCHASE("供应商采购"),
    TRANSFER("门店调拨"),
    MIXED("调拨加采购");

    private final String displayName;

    DecisionFulfillmentType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
