package com.retailmind.server.dto.purchase;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.LocalDate;

public record PurchaseConfirmRequest(
        @NotBlank(message = "供应商确认号不能为空")
        @Size(max = 100, message = "供应商确认号不能超过100个字符")
        String supplierConfirmationNo,

        LocalDate expectedArrivalDate,

        @Size(max = 500, message = "备注不能超过500个字符")
        String remark
) {
}
