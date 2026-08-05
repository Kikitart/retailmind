package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum PurchaseOrderStatus {
    CREATED("待供应商确认"),
    CONFIRMED("供应商已确认"),
    SHIPPED("已发货"),
    PARTIALLY_RECEIVED("部分到货"),
    RECEIVED("已全部入库"),
    CANCELLED("已取消");

    private final String displayName;
}
