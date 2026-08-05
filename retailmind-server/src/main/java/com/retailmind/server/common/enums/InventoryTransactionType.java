package com.retailmind.server.common.enums;

import lombok.Getter;

@Getter
public enum InventoryTransactionType {
    PURCHASE_IN_TRANSIT("采购发货转在途"),
    PURCHASE_INBOUND("采购到货入库"),
    TRANSFER_RESERVATION("门店调拨库存预留"),
    TRANSFER_OUT("门店调拨出库"),
    TRANSFER_IN_TRANSIT("门店调拨转在途"),
    TRANSFER_IN("门店调拨入库"),
    SALE("销售出库"),
    MANUAL_ADJUSTMENT("人工库存调整");

    private final String displayName;

    InventoryTransactionType(String displayName) {
        this.displayName = displayName;
    }
}
