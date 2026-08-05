package com.retailmind.server.common.enums;

public enum TransferActionType {

    CREATE("创建草稿"),
    SUBMIT("提交审批"),
    APPROVE("审批通过"),
    REJECT("审批驳回"),
    SHIP("确认发货"),
    RECEIVE("确认收货"),
    CANCEL("取消调拨");

    private final String displayName;

    TransferActionType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }
}
