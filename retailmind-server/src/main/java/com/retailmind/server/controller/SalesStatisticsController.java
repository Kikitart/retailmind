package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.dto.sales.SalesStatisticsResponse;
import com.retailmind.server.service.SalesStatisticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/sales/statistics")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class SalesStatisticsController {

    private final SalesStatisticsService salesStatisticsService;

    @GetMapping("/{storeId}/{productId}")
    public ApiResponse<SalesStatisticsResponse> statistics(
            @PathVariable Long storeId,
            @PathVariable Long productId
    ) {
        return ApiResponse.success(
                salesStatisticsService.getStatistics(storeId, productId)
        );
    }
}
