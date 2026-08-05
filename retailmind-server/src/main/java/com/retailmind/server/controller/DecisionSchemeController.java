package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.decision.DecisionExecutionDraftResponse;
import com.retailmind.server.dto.decision.DecisionSchemeDetailResponse;
import com.retailmind.server.dto.decision.DecisionSchemeListItemResponse;
import com.retailmind.server.dto.decision.DecisionSchemeQuery;
import com.retailmind.server.dto.decision.GenerateDecisionSchemeRequest;
import com.retailmind.server.dto.decision.UpdateDecisionSchemeItemRequest;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanDetailResponse;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.DecisionSchemeService;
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
@RequestMapping("/api/decision-schemes")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class DecisionSchemeController {

    private final DecisionSchemeService decisionSchemeService;

    @GetMapping
    public ApiResponse<PageResponse<DecisionSchemeListItemResponse>> querySchemes(
            @Valid @ModelAttribute DecisionSchemeQuery query,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                decisionSchemeService.querySchemes(query, loginUser)
        );
    }

    @GetMapping("/{schemeId}")
    public ApiResponse<DecisionSchemeDetailResponse> getSchemeDetail(
            @PathVariable Long schemeId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                decisionSchemeService.getSchemeDetail(schemeId, loginUser)
        );
    }

    @PostMapping("/generate")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<DecisionSchemeDetailResponse> generateScheme(
            @Valid @RequestBody GenerateDecisionSchemeRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                decisionSchemeService.generateScheme(request, loginUser)
        );
    }

    @PutMapping("/{schemeId}/items/{itemId}")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<DecisionSchemeDetailResponse> updateItem(
            @PathVariable Long schemeId,
            @PathVariable Long itemId,
            @Valid @RequestBody UpdateDecisionSchemeItemRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                decisionSchemeService.updateItem(
                        schemeId,
                        itemId,
                        request,
                        loginUser
                )
        );
    }

    @DeleteMapping("/{schemeId}/items/{itemId}")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<DecisionSchemeDetailResponse> deleteItem(
            @PathVariable Long schemeId,
            @PathVariable Long itemId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                decisionSchemeService.deleteItem(schemeId, itemId, loginUser)
        );
    }

    @PostMapping("/{schemeId}/recalculate")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<DecisionSchemeDetailResponse> recalculate(
            @PathVariable Long schemeId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                decisionSchemeService.recalculate(schemeId, loginUser)
        );
    }

    @DeleteMapping("/{schemeId}")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<Void> deleteScheme(
            @PathVariable Long schemeId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        decisionSchemeService.deleteScheme(schemeId, loginUser);
        return ApiResponse.success();
    }

    @PostMapping("/{schemeId}/convert-to-replenishment-draft")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<ReplenishmentPlanDetailResponse> convertToReplenishmentDraft(
            @PathVariable Long schemeId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                decisionSchemeService.convertToReplenishmentDraft(
                        schemeId,
                        loginUser
                )
        );
    }

    @PostMapping("/{schemeId}/convert-to-execution-drafts")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<DecisionExecutionDraftResponse> convertToExecutionDrafts(
            @PathVariable Long schemeId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                decisionSchemeService.convertToExecutionDrafts(
                        schemeId,
                        loginUser
                )
        );
    }

}
