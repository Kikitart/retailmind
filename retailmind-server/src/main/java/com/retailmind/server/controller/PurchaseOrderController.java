package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.purchase.PurchaseCancelRequest;
import com.retailmind.server.dto.purchase.PurchaseConfirmRequest;
import com.retailmind.server.dto.purchase.PurchaseOrderCreationResponse;
import com.retailmind.server.dto.purchase.PurchaseOrderDetailResponse;
import com.retailmind.server.dto.purchase.PurchaseOrderListItemResponse;
import com.retailmind.server.dto.purchase.PurchaseOrderQuery;
import com.retailmind.server.dto.purchase.PurchaseReceiptResponse;
import com.retailmind.server.dto.purchase.PurchaseReceiveRequest;
import com.retailmind.server.dto.purchase.PurchaseShipRequest;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.PurchaseOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/purchase-orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class PurchaseOrderController {

    private final PurchaseOrderService purchaseOrderService;

    @GetMapping
    public ApiResponse<PageResponse<PurchaseOrderListItemResponse>> queryOrders(
            @Valid @ModelAttribute PurchaseOrderQuery query,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(purchaseOrderService.queryOrders(query, loginUser));
    }

    @GetMapping("/{orderId}")
    public ApiResponse<PurchaseOrderDetailResponse> getDetail(
            @PathVariable Long orderId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(purchaseOrderService.getOrderDetail(orderId, loginUser));
    }

    @PostMapping("/from-replenishment-plan/{planId}")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<PurchaseOrderCreationResponse> createFromApprovedPlan(
            @PathVariable Long planId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(purchaseOrderService.createFromApprovedPlan(planId, loginUser));
    }

    @PostMapping("/{orderId}/confirm")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<PurchaseOrderDetailResponse> confirm(
            @PathVariable Long orderId,
            @Valid @RequestBody PurchaseConfirmRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(purchaseOrderService.confirm(orderId, request, loginUser));
    }

    @PostMapping("/{orderId}/ship")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<PurchaseOrderDetailResponse> ship(
            @PathVariable Long orderId,
            @Valid @RequestBody PurchaseShipRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(purchaseOrderService.ship(orderId, request, loginUser));
    }

    @PostMapping("/{orderId}/receive")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<PurchaseReceiptResponse> receive(
            @PathVariable Long orderId,
            @Valid @RequestBody PurchaseReceiveRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(purchaseOrderService.receive(orderId, request, loginUser));
    }

    @PostMapping("/{orderId}/cancel")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<PurchaseOrderDetailResponse> cancel(
            @PathVariable Long orderId,
            @Valid @RequestBody(required = false) PurchaseCancelRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(purchaseOrderService.cancel(orderId, request, loginUser));
    }
}
