package com.retailmind.server.dto.purchase;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record PurchaseShipRequest(
        @NotBlank(message = "发货单号不能为空")
        @Size(max = 100, message = "发货单号不能超过100个字符")
        String shipmentNo,

        @Size(max = 500, message = "备注不能超过500个字符")
        String remark
) {
}
