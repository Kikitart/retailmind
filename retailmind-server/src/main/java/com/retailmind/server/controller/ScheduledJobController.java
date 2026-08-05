package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.job.ScheduledJobQuery;
import com.retailmind.server.dto.job.ScheduledJobResponse;
import com.retailmind.server.service.ScheduledJobService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/scheduled-jobs")
@RequiredArgsConstructor
@PreAuthorize("hasRole('PURCHASER')")
public class ScheduledJobController {

    private final ScheduledJobService scheduledJobService;

    @GetMapping
    public ApiResponse<PageResponse<ScheduledJobResponse>> queryLogs(
            @Valid @ModelAttribute ScheduledJobQuery query
    ) {
        return ApiResponse.success(scheduledJobService.queryLogs(query));
    }

    @PostMapping("/demand-forecast/run")
    public ApiResponse<ScheduledJobResponse> runDemandForecast(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate businessDate
    ) {
        return ApiResponse.success(
                scheduledJobService.runDemandForecast(businessDate, "MANUAL")
        );
    }

    @PostMapping("/inventory-risk/run")
    public ApiResponse<ScheduledJobResponse> runInventoryRisk(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate businessDate
    ) {
        return ApiResponse.success(
                scheduledJobService.runInventoryRiskScan(businessDate, "MANUAL")
        );
    }

    @PostMapping("/forecast-evaluation/run")
    public ApiResponse<ScheduledJobResponse> runForecastEvaluation(
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate businessDate
    ) {
        return ApiResponse.success(
                scheduledJobService.runForecastEvaluation(businessDate, "MANUAL")
        );
    }
}
