package com.retailmind.server.dto.purchase;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record PurchaseReceiveItemRequest(
        @NotNull(message = "采购单明细ID不能为空")
        Long purchaseOrderItemId,

        @Min(value = 1, message = "本次到货数量必须大于0")
        int receivedQuantity
) {
}
