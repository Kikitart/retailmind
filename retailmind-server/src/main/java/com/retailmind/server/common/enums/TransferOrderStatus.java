package com.retailmind.server.common.enums;

public enum TransferOrderStatus {

    DRAFT("草稿"),
    PENDING("待审批"),
    APPROVED("已通过"),
    REJECTED("已驳回"),
    IN_TRANSIT("调拨在途"),
    COMPLETED("已完成"),
    CANCELLED("已取消");

    private final String displayName;

    TransferOrderStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
