package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ApprovalActionType {

    SUBMIT("提交审批"),
    APPROVE("审批通过"),
    REJECT("审批驳回"),
    CANCEL("取消计划");

    private final String displayName;
}
