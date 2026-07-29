package com.retailmind.server.dto.product;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class ProductListItemResponse {

    private Long id;
    private String productCode;
    private String productName;
    private Long categoryId;
    private String categoryName;
    private String unit;
    private BigDecimal costPrice;
    private BigDecimal salePrice;
    private LocalDate launchDate;
    private Boolean enabled;
}
