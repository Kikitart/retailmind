package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReplenishmentSourceType {

    MANUAL("人工创建"),
    DECISION("决策方案生成"),
    AGENT("Agent生成");

    private final String displayName;
}
