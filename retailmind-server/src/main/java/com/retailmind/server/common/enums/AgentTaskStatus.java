package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AgentTaskStatus {
    CREATED("已创建"),
    RUNNING("执行中"),
    WAITING_CONFIRMATION("等待人工确认"),
    SUCCEEDED("已完成"),
    FAILED("失败"),
    CANCELLED("已取消");

    private final String displayName;

    public boolean isTerminal() {
        return this == SUCCEEDED || this == FAILED || this == CANCELLED;
    }
}
