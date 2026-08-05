package com.retailmind.server.dto.transfer;

import jakarta.validation.constraints.Size;

public record TransferOperationRequest(
        @Size(max = 500, message = "操作说明不能超过500个字符")
        String comment
) {
}
