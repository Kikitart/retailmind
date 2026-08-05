package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.dto.dashboard.DashboardOverviewResponse;
import com.retailmind.server.service.DashboardService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/dashboard")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class DashboardController {

    private final DashboardService dashboardService;

    @GetMapping("/overview")
    public ApiResponse<DashboardOverviewResponse> overview(
            @RequestParam(required = false) Long storeId,
            @RequestParam(required = false) Integer trendDays,
            @RequestParam(required = false) Integer salesDays,
            @RequestParam(required = false) Integer supplierDays
    ) {
        return ApiResponse.success(
                dashboardService.overview(storeId, trendDays, salesDays, supplierDays)
        );
    }
}
