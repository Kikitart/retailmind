package com.retailmind.server.dto.replenishment;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ReplenishmentItemRequest(

        @NotNull(message = "商品ID不能为空")
        Long productId,

        @NotNull(message = "申请数量不能为空")
        @Min(value = 1, message = "申请数量必须大于0")
        Integer requestedQuantity,

        @Size(max = 500, message = "补货原因不能超过500个字符")
        String reason
) {
}
