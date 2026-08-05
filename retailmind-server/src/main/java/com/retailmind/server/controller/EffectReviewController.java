package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.review.DecisionAdoptionQuery;
import com.retailmind.server.dto.review.DecisionAdoptionReviewResponse;
import com.retailmind.server.dto.review.ForecastAccuracyQuery;
import com.retailmind.server.dto.review.ForecastAccuracyReviewResponse;
import com.retailmind.server.dto.review.ReplenishmentEffectQuery;
import com.retailmind.server.dto.review.ReplenishmentEffectRefreshResponse;
import com.retailmind.server.dto.review.ReplenishmentEffectResponse;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.EffectReviewService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/effect-reviews")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class EffectReviewController {

    private final EffectReviewService effectReviewService;

    @GetMapping("/forecasts")
    public ApiResponse<ForecastAccuracyReviewResponse> queryForecastAccuracy(
            @Valid @ModelAttribute ForecastAccuracyQuery query
    ) {
        return ApiResponse.success(
                effectReviewService.queryForecastAccuracy(query)
        );
    }

    @GetMapping("/replenishments")
    public ApiResponse<PageResponse<ReplenishmentEffectResponse>> queryReplenishmentEffects(
            @Valid @ModelAttribute ReplenishmentEffectQuery query,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                effectReviewService.queryReplenishmentEffects(query, loginUser)
        );
    }

    @GetMapping("/replenishments/{planId}")
    public ApiResponse<List<ReplenishmentEffectResponse>> getPlanEffects(
            @PathVariable Long planId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                effectReviewService.getPlanEffects(planId, loginUser)
        );
    }

    @PostMapping("/replenishments/{planId}/refresh")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<ReplenishmentEffectRefreshResponse> refreshPlanEffects(
            @PathVariable Long planId
    ) {
        return ApiResponse.success(
                effectReviewService.refreshPlanEffects(planId)
        );
    }

    @GetMapping("/decisions")
    public ApiResponse<DecisionAdoptionReviewResponse> queryDecisionAdoption(
            @Valid @ModelAttribute DecisionAdoptionQuery query,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                effectReviewService.queryDecisionAdoption(query, loginUser)
        );
    }
}
