package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReplenishmentPlanStatus {

    DRAFT("草稿"),
    PENDING("待审批"),
    APPROVED("已通过"),
    REJECTED("已驳回"),
    CANCELLED("已取消");

    private final String displayName;
}
