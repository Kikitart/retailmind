package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.dto.inventory.InventoryRiskDetailResponse;
import com.retailmind.server.dto.inventory.InventoryRiskPageResponse;
import com.retailmind.server.dto.inventory.InventoryRiskQuery;
import com.retailmind.server.service.InventoryRiskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/inventory-risks")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class InventoryRiskController {

    private final InventoryRiskService inventoryRiskService;

    @GetMapping
    public ApiResponse<InventoryRiskPageResponse> queryRisks(
            @Valid @ModelAttribute InventoryRiskQuery query
    ) {
        return ApiResponse.success(inventoryRiskService.queryRisks(query));
    }

    @GetMapping("/{storeId}/{productId}")
    public ApiResponse<InventoryRiskDetailResponse> riskDetail(
            @PathVariable Long storeId,
            @PathVariable Long productId,
            @RequestParam(required = false) Integer horizonDays,
            @RequestParam(required = false) String forecastMethod
    ) {
        return ApiResponse.success(
                inventoryRiskService.getRiskDetail(
                        storeId,
                        productId,
                        horizonDays,
                        forecastMethod
                )
        );
    }
}
