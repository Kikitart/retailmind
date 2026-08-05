package com.retailmind.server.dto.transfer;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record CreateTransferOrderRequest(
        @NotNull(message = "调出门店ID不能为空")
        Long sourceStoreId,

        @NotNull(message = "调入门店ID不能为空")
        Long targetStoreId,

        Long decisionSchemeId,

        @NotEmpty(message = "调拨商品不能为空")
        List<@Valid TransferOrderItemRequest> items,

        @Size(max = 500, message = "备注不能超过500个字符")
        String remark
) {
}
