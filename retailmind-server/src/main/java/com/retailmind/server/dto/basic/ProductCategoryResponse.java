package com.retailmind.server.dto.basic;

import com.retailmind.server.entity.ProductCategory;

public record ProductCategoryResponse(
        Long id,
        String categoryCode,
        String categoryName,
        Integer sortOrder
) {
    public static ProductCategoryResponse from(ProductCategory category) {
        return new ProductCategoryResponse(
                category.getId(),
                category.getCategoryCode(),
                category.getCategoryName(),
                category.getSortOrder()
        );
    }
}
