package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ReplenishmentSourceType {

    MANUAL("人工创建"),
    AGENT("Agent生成");

    private final String displayName;
}
