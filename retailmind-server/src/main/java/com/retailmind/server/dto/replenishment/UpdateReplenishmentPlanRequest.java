package com.retailmind.server.dto.replenishment;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.Size;

import java.util.List;

public record UpdateReplenishmentPlanRequest(

        @Size(max = 500, message = "备注不能超过500个字符")
        String remark,

        @Valid
        @NotEmpty(message = "补货明细不能为空")
        List<ReplenishmentItemRequest> items
) {
}
