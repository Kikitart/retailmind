package com.retailmind.server.common.enums;

public enum DecisionSchemeStatus {

    DRAFT("草稿"),
    CONVERTED("已生成执行草稿");

    private final String displayName;

    DecisionSchemeStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
