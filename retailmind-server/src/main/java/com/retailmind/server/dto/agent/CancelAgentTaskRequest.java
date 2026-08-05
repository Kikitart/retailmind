package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.Size;

public record CancelAgentTaskRequest(
        @Size(max = 500, message = "取消原因不能超过500个字符") String reason
) {
}
