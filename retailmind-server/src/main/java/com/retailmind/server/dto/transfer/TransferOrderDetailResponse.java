package com.retailmind.server.dto.transfer;

import java.util.List;

public record TransferOrderDetailResponse(
        TransferOrderListItemResponse order,
        List<TransferOrderItemResponse> items,
        List<TransferActionLogResponse> actionLogs
) {
}
