package com.retailmind.server.dto.transfer;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record TransferOrderItemRequest(
        @NotNull(message = "商品ID不能为空")
        Long productId,

        @NotNull(message = "调拨数量不能为空")
        @Min(value = 1, message = "调拨数量必须大于0")
        Integer requestedQuantity
) {
}
