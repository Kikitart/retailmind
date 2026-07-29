package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum InventoryRiskLevel {

    HIGH("高风险"),
    MEDIUM("中风险"),
    LOW("低风险"),
    NO_SALES("无销量");

    private final String displayName;
}
