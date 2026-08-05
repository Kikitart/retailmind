package com.retailmind.server.dto.agent;

import com.retailmind.server.dto.replenishment.ReplenishmentItemRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record PrepareReplenishmentDraftToolRequest(
        @NotNull(message = "Agent任务ID不能为空") Long taskId,
        @NotNull(message = "门店ID不能为空") Long storeId,
        @Size(max = 500, message = "备注不能超过500个字符") String remark,
        @Valid @NotEmpty(message = "补货明细不能为空") List<ReplenishmentItemRequest> items,
        @NotBlank(message = "写操作幂等键不能为空")
        @Size(max = 100, message = "写操作幂等键不能超过100个字符") String idempotencyKey
) {
}
