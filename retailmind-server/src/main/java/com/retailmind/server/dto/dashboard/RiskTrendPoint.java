package com.retailmind.server.dto.dashboard;

import lombok.Data;

import java.time.LocalDate;

@Data
public class RiskTrendPoint {
    private LocalDate snapshotDate;
    private Long stockoutCount;
    private Long lowStockCount;
    private Long overstockCount;
    private Long noSalesCount;
}
