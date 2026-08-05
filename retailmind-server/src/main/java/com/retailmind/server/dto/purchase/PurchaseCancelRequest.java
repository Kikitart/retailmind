package com.retailmind.server.dto.purchase;

import jakarta.validation.constraints.Size;

public record PurchaseCancelRequest(
        @Size(max = 500, message = "取消原因不能超过500个字符")
        String reason
) {
}
