package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.dto.agent.AgentDraftPreparationResponse;
import com.retailmind.server.dto.agent.AgentToolDefinitionResponse;
import com.retailmind.server.dto.agent.AgentToolResult;
import com.retailmind.server.dto.agent.AgentWriteConfirmationResponse;
import com.retailmind.server.dto.agent.CalculateReplenishmentToolRequest;
import com.retailmind.server.dto.agent.GetReplenishmentDetailToolRequest;
import com.retailmind.server.dto.agent.PrepareReplenishmentDraftToolRequest;
import com.retailmind.server.dto.agent.QueryInventoryRiskToolRequest;
import com.retailmind.server.dto.agent.QueryProductSalesToolRequest;
import com.retailmind.server.dto.agent.QueryStoreInventoryToolRequest;
import com.retailmind.server.dto.agent.QuerySupplierRuleToolRequest;
import com.retailmind.server.dto.agent.RejectAgentWriteRequest;
import com.retailmind.server.dto.agent.ReplenishmentCalculationToolResponse;
import com.retailmind.server.dto.agent.StoreInventoryToolResponse;
import com.retailmind.server.dto.agent.SupplierRuleToolResponse;
import com.retailmind.server.dto.inventory.InventoryRiskPageResponse;
import com.retailmind.server.dto.replenishment.ReplenishmentPlanDetailResponse;
import com.retailmind.server.dto.sales.SalesStatisticsResponse;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.AgentToolGatewayService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/agent-tools")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class AgentToolController {

    private final AgentToolGatewayService gatewayService;

    @GetMapping("/definitions")
    public ApiResponse<List<AgentToolDefinitionResponse>> listDefinitions() {
        return ApiResponse.success(gatewayService.listToolDefinitions());
    }

    @PostMapping("/query-inventory-risk")
    public ApiResponse<AgentToolResult<InventoryRiskPageResponse>> queryInventoryRisk(
            @Valid @RequestBody QueryInventoryRiskToolRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(gatewayService.queryInventoryRisk(request, loginUser));
    }

    @PostMapping("/query-store-inventory")
    public ApiResponse<AgentToolResult<StoreInventoryToolResponse>> queryStoreInventory(
            @Valid @RequestBody QueryStoreInventoryToolRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(gatewayService.queryStoreInventory(request, loginUser));
    }

    @PostMapping("/query-product-sales")
    public ApiResponse<AgentToolResult<SalesStatisticsResponse>> queryProductSales(
            @Valid @RequestBody QueryProductSalesToolRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(gatewayService.queryProductSales(request, loginUser));
    }

    @PostMapping("/query-supplier-rule")
    public ApiResponse<AgentToolResult<List<SupplierRuleToolResponse>>> querySupplierRule(
            @Valid @RequestBody QuerySupplierRuleToolRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(gatewayService.querySupplierRule(request, loginUser));
    }

    @PostMapping("/calculate-replenishment")
    public ApiResponse<AgentToolResult<ReplenishmentCalculationToolResponse>> calculateReplenishment(
            @Valid @RequestBody CalculateReplenishmentToolRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(gatewayService.calculateReplenishment(request, loginUser));
    }

    @PostMapping("/get-replenishment-detail")
    public ApiResponse<AgentToolResult<ReplenishmentPlanDetailResponse>> getReplenishmentDetail(
            @Valid @RequestBody GetReplenishmentDetailToolRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(gatewayService.getReplenishmentDetail(request, loginUser));
    }

    @PostMapping("/create-replenishment-draft/prepare")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<AgentDraftPreparationResponse> prepareReplenishmentDraft(
            @Valid @RequestBody PrepareReplenishmentDraftToolRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(gatewayService.prepareReplenishmentDraft(request, loginUser));
    }

    @PostMapping("/create-replenishment-draft/confirm/{confirmationId}")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<AgentToolResult<ReplenishmentPlanDetailResponse>> confirmReplenishmentDraft(
            @PathVariable Long confirmationId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                gatewayService.confirmReplenishmentDraft(confirmationId, loginUser)
        );
    }

    @PostMapping("/create-replenishment-draft/reject/{confirmationId}")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<AgentWriteConfirmationResponse> rejectReplenishmentDraft(
            @PathVariable Long confirmationId,
            @Valid @RequestBody(required = false) RejectAgentWriteRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(gatewayService.rejectReplenishmentDraft(
                confirmationId,
                request == null ? null : request.reason(),
                loginUser
        ));
    }
}
