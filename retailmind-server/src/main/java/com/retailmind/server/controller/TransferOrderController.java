package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.transfer.CreateTransferOrderRequest;
import com.retailmind.server.dto.transfer.TransferDecisionRequest;
import com.retailmind.server.dto.transfer.TransferOperationRequest;
import com.retailmind.server.dto.transfer.TransferOrderDetailResponse;
import com.retailmind.server.dto.transfer.TransferOrderListItemResponse;
import com.retailmind.server.dto.transfer.TransferOrderQuery;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.TransferOrderService;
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
@RequestMapping("/api/transfer-orders")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class TransferOrderController {

    private final TransferOrderService transferOrderService;

    @GetMapping
    public ApiResponse<PageResponse<TransferOrderListItemResponse>> queryOrders(
            @Valid @ModelAttribute TransferOrderQuery query,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(transferOrderService.queryOrders(query, loginUser));
    }

    @GetMapping("/{orderId}")
    public ApiResponse<TransferOrderDetailResponse> getDetail(
            @PathVariable Long orderId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(transferOrderService.getOrderDetail(orderId, loginUser));
    }

    @PostMapping
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<TransferOrderDetailResponse> create(
            @Valid @RequestBody CreateTransferOrderRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(transferOrderService.createOrder(request, loginUser));
    }

    @PostMapping("/{orderId}/submit")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<TransferOrderDetailResponse> submit(
            @PathVariable Long orderId,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(transferOrderService.submit(orderId, loginUser));
    }

    @PostMapping("/{orderId}/approve")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<TransferOrderDetailResponse> approve(
            @PathVariable Long orderId,
            @Valid @RequestBody TransferDecisionRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(transferOrderService.approve(orderId, request, loginUser));
    }

    @PostMapping("/{orderId}/reject")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<TransferOrderDetailResponse> reject(
            @PathVariable Long orderId,
            @Valid @RequestBody TransferDecisionRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(transferOrderService.reject(orderId, request, loginUser));
    }

    @PostMapping("/{orderId}/ship")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<TransferOrderDetailResponse> ship(
            @PathVariable Long orderId,
            @Valid @RequestBody(required = false) TransferOperationRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        TransferOperationRequest actual = request == null ? new TransferOperationRequest(null) : request;
        return ApiResponse.success(transferOrderService.ship(orderId, actual, loginUser));
    }

    @PostMapping("/{orderId}/receive")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<TransferOrderDetailResponse> receive(
            @PathVariable Long orderId,
            @Valid @RequestBody(required = false) TransferOperationRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        TransferOperationRequest actual = request == null ? new TransferOperationRequest(null) : request;
        return ApiResponse.success(transferOrderService.receive(orderId, actual, loginUser));
    }

    @PostMapping("/{orderId}/cancel")
    @PreAuthorize("hasRole('OPERATOR')")
    public ApiResponse<TransferOrderDetailResponse> cancel(
            @PathVariable Long orderId,
            @Valid @RequestBody(required = false) TransferOperationRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        TransferOperationRequest actual = request == null ? new TransferOperationRequest(null) : request;
        return ApiResponse.success(transferOrderService.cancel(orderId, actual, loginUser));
    }
}
