package com.retailmind.server.dto.transaction;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ManualInventoryAdjustmentRequest(
        @NotNull(message = "storeId不能为空")
        Long storeId,

        @NotNull(message = "productId不能为空")
        Long productId,

        @NotNull(message = "changeQuantity不能为空")
        Integer changeQuantity,

        @NotBlank(message = "idempotencyKey不能为空")
        @Size(max = 100, message = "idempotencyKey不能超过100个字符")
        String idempotencyKey,

        @NotBlank(message = "reason不能为空")
        @Size(max = 500, message = "reason不能超过500个字符")
        String reason
) {
}
