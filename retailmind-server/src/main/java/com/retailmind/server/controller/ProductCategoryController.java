package com.retailmind.server.controller;

import com.retailmind.server.common.api.ApiResponse;
import com.retailmind.server.dto.basic.ProductCategoryResponse;
import com.retailmind.server.service.BasicDataService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/product-categories")
@RequiredArgsConstructor
@PreAuthorize("hasAnyRole('OPERATOR','PURCHASER')")
public class ProductCategoryController {

    private final BasicDataService basicDataService;

    @GetMapping
    public ApiResponse<List<ProductCategoryResponse>> listCategories() {
        return ApiResponse.success(basicDataService.listEnabledCategories());
    }
}
