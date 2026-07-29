package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.dto.product.ProductListItemResponse;
import com.retailmind.server.dto.product.ProductQuery;
import com.retailmind.server.dto.sales.SalesTrendResponse;
import com.retailmind.server.service.ProductService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/products")
@RequiredArgsConstructor
@Validated
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class ProductController {

    private final ProductService productService;

    @GetMapping
    public ApiResponse<PageResponse<ProductListItemResponse>> queryProducts(
            @Valid @ModelAttribute ProductQuery query
    ) {
        return ApiResponse.success(productService.queryProducts(query));
    }

    @GetMapping("/{productId}/sales-trend")
    public ApiResponse<SalesTrendResponse> salesTrend(
            @PathVariable Long productId,
            @RequestParam Long storeId,
            @RequestParam(defaultValue = "14")
            @Min(value = 1, message = "统计天数不能小于1")
            @Max(value = 180, message = "统计天数不能超过180")
            int days
    ) {
        return ApiResponse.success(
                productService.getSalesTrend(productId, storeId, days)
        );
    }
}
