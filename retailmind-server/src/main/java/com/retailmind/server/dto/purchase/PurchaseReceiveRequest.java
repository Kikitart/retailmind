package com.retailmind.server.dto.purchase;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PurchaseReceiveRequest(
        @NotBlank(message = "幂等请求号不能为空")
        @Size(max = 100, message = "幂等请求号不能超过100个字符")
        String idempotencyKey,

        @NotEmpty(message = "到货明细不能为空")
        List<@Valid PurchaseReceiveItemRequest> items,

        @Size(max = 500, message = "备注不能超过500个字符")
        String remark
) {
}
