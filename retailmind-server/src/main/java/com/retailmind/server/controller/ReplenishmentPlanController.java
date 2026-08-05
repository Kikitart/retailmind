package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.replenishment.ApprovalDecisionRequest;
import com.retailmind.server.dto.replenishment.CreateReplenishmentPlanRequest;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanDetailResponse;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanListItemResponse;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanQuery;
import com.retailmind.server.dto.replenishment.UpdateReplenishmentPlanRequest;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.ReplenishmentPlanService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/replenishment-plans")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class ReplenishmentPlanController {

    private final ReplenishmentPlanService replenishmentPlanService;

    @GetMapping
    public ApiResponse<PageResponse<ReplenishmentPlanListItemResponse>> queryPlans(
            @Valid @ModelAttribute ReplenishmentPlanQuery query
    ) {
        return ApiResponse.success(
                replenishmentPlanService.queryPlans(query)
        );
    }

    @GetMapping("/by-no/{planNo}")
    public ApiResponse<ReplenishmentPlanDetailResponse> getPlanDetailByPlanNo(
            @PathVariable String planNo
    ) {
        return ApiResponse.success(
                replenishmentPlanService.getPlanDetailByPlanNo(planNo)
        );
    }

    @GetMapping("/{planId}")
    public ApiResponse<ReplenishmentPlanDetailResponse> getPlanDetail(
            @PathVariable Long planId
    ) {
        return ApiResponse.success(
                replenishmentPlanService.getPlanDetail(planId)
        );
    }

    @PostMapping
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<ReplenishmentPlanDetailResponse> createPlan(
            @Valid @RequestBody CreateReplenishmentPlanRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                replenishmentPlanService.createPlan(request, loginUser)
        );
    }

    @PutMapping("/{planId}")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<ReplenishmentPlanDetailResponse> updateDraft(
            @PathVariable Long planId,
            @Valid @RequestBody UpdateReplenishmentPlanRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                replenishmentPlanService.updateDraft(planId, request, loginUser)
        );
    }

    @DeleteMapping("/{planId}")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<Void> deleteDraft(
            @PathVariable Long planId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        replenishmentPlanService.deleteDraft(planId, loginUser);
        return ApiResponse.success();
    }

    @PostMapping("/{planId}/submit")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<ReplenishmentPlanDetailResponse> submitPlan(
            @PathVariable Long planId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                replenishmentPlanService.submitPlan(planId, loginUser)
        );
    }

    @PostMapping("/{planId}/approve")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<ReplenishmentPlanDetailResponse> approvePlan(
            @PathVariable Long planId,
            @Valid @RequestBody ApprovalDecisionRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                replenishmentPlanService.approvePlan(planId, request, loginUser)
        );
    }

    @PostMapping("/{planId}/reject")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<ReplenishmentPlanDetailResponse> rejectPlan(
            @PathVariable Long planId,
            @Valid @RequestBody ApprovalDecisionRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                replenishmentPlanService.rejectPlan(planId, request, loginUser)
        );
    }
}
