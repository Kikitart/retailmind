package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.dto.forecast.DemandForecastCalculateRequest;
import com.retailmind.server.dto.forecast.DemandForecastComparisonResponse;
import com.retailmind.server.dto.forecast.DemandForecastResponse;
import com.retailmind.server.dto.forecast.ForecastEvaluationResponse;
import com.retailmind.server.service.DemandForecastService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/api/demand-forecasts")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class DemandForecastController {

    private final DemandForecastService demandForecastService;

    @GetMapping("/{storeId}/{productId}")
    public ApiResponse<DemandForecastResponse> preview(
            @PathVariable Long storeId,
            @PathVariable Long productId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate forecastDate,
            @RequestParam(required = false) Integer horizonDays,
            @RequestParam(required = false) String method
    ) {
        return ApiResponse.success(
                demandForecastService.preview(
                        storeId,
                        productId,
                        forecastDate,
                        horizonDays,
                        method
                )
        );
    }

    @GetMapping("/{storeId}/{productId}/comparison")
    public ApiResponse<DemandForecastComparisonResponse> comparison(
            @PathVariable Long storeId,
            @PathVariable Long productId,
            @RequestParam(required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
            LocalDate forecastDate,
            @RequestParam(required = false) Integer horizonDays
    ) {
        return ApiResponse.success(
                demandForecastService.compare(
                        storeId,
                        productId,
                        forecastDate,
                        horizonDays
                )
        );
    }

    @PostMapping("/calculate")
    public ApiResponse<DemandForecastResponse> calculate(
            @Valid @RequestBody DemandForecastCalculateRequest request
    ) {
        return ApiResponse.success(demandForecastService.calculateAndSave(request));
    }

    @PostMapping("/{forecastId}/evaluate")
    public ApiResponse<ForecastEvaluationResponse> evaluate(
            @PathVariable Long forecastId
    ) {
        return ApiResponse.success(demandForecastService.evaluate(forecastId));
    }
}
