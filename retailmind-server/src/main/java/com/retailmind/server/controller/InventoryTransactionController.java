package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.transaction.InventoryTransactionQuery;
import com.retailmind.server.dto.transaction.InventoryTransactionResponse;
import com.retailmind.server.dto.transaction.ManualInventoryAdjustmentRequest;
import com.retailmind.server.security.LoginUser;
import com.retailmind.server.service.InventoryTransactionService;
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
@RequestMapping("/api/inventory-transactions")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class InventoryTransactionController {

    private final InventoryTransactionService inventoryTransactionService;

    @GetMapping
    public ApiResponse<PageResponse<InventoryTransactionResponse>> queryTransactions(
            @Valid @ModelAttribute InventoryTransactionQuery query
    ) {
        return ApiResponse.success(
                inventoryTransactionService.queryTransactions(query)
        );
    }

    @GetMapping("/{id}")
    public ApiResponse<InventoryTransactionResponse> getTransaction(
            @PathVariable Long id
    ) {
        return ApiResponse.success(
                inventoryTransactionService.getTransaction(id)
        );
    }

    @PostMapping("/manual-adjustments")
    @PreAuthorize("hasRole('PURCHASER')")
    public ApiResponse<InventoryTransactionResponse> manualAdjustment(
            @Valid @RequestBody ManualInventoryAdjustmentRequest request,
            @AuthenticationPrincipal LoginUser loginUser
    ) {
        return ApiResponse.success(
                inventoryTransactionService.manualAdjustment(request, loginUser)
        );
    }
}
