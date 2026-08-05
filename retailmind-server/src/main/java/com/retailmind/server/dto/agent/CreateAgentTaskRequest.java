package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record CreateAgentTaskRequest(
        @NotBlank(message = "用户问题不能为空")
        @Size(max = 1000, message = "用户问题不能超过1000个字符")
        String question,

        @Size(max = 64, message = "意图不能超过64个字符")
        String intent,

        Map<String, Object> context,

        @Min(value = 1, message = "最大工具调用次数不能小于1")
        @Max(value = 20, message = "最大工具调用次数不能超过20")
        Integer maxToolCalls,

        @NotBlank(message = "幂等键不能为空")
        @Size(max = 100, message = "幂等键不能超过100个字符")
        String idempotencyKey
) {
}
