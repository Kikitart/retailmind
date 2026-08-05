package com.retailmind.server.common.enums;

import lombok.Getter;

@Getter
public enum ReplenishmentEffectStatus {
    NOT_STARTED("尚未到货"),
    IN_PROGRESS("执行中"),
    COMPLETED("已完成");

    private final String displayName;

    ReplenishmentEffectStatus(String displayName) {
        this.displayName = displayName;
    }
}
