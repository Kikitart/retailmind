package com.retailmind.server.dto.replenishment;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ApprovalDecisionRequest(

        @NotBlank(message = "审批意见不能为空")
        @Size(max = 500, message = "审批意见不能超过500个字符")
        String opinion
) {
}
