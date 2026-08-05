package com.retailmind.server.dto.agent;

import jakarta.validation.constraints.Size;

public record RejectAgentWriteRequest(
        @Size(max = 500, message = "拒绝原因不能超过500个字符") String reason
) {
}
