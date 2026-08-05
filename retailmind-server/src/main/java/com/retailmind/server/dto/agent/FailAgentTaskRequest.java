package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FailAgentTaskRequest(
        @NotBlank(message = "错误码不能为空")
        @Size(max = 100, message = "错误码不能超过100个字符") String errorCode,
        @NotBlank(message = "错误信息不能为空")
        @Size(max = 1000, message = "错误信息不能超过1000个字符") String errorMessage
) {
}
