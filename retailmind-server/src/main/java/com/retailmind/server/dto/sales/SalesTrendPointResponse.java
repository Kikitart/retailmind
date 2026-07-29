package com.retailmind.server.dto.sales;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;

@Data
public class SalesTrendPointResponse {

    private LocalDate saleDate;
    private Integer saleQuantity;
    private BigDecimal saleAmount;
}
