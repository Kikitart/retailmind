package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.Map;

public record AppendAgentOrchestrationStepRequest(
        @NotBlank(message = "节点名称不能为空")
        @Size(max = 100, message = "节点名称不能超过100个字符")
        String nodeName,
        @NotBlank(message = "步骤类型不能为空") String stepType,
        @NotBlank(message = "步骤状态不能为空") String status,
        Map<String, Object> request,
        Map<String, Object> response,
        @Size(max = 100, message = "错误码不能超过100个字符") String errorCode,
        @Size(max = 1000, message = "错误信息不能超过1000个字符") String errorMessage
) {
}
