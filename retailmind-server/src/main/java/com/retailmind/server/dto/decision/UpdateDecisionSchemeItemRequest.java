package com.retailmind.server.dto.decision;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record UpdateDecisionSchemeItemRequest(

        @NotNull(message = "分配数量不能为空")
        @Min(value = 0, message = "分配数量不能小于0")
        Integer allocatedQuantity,

        @Size(max = 500, message = "调整原因不能超过500个字符")
        String reason
) {
}
