package com.retailmind.server.dto.review;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ForecastAccuracyRecordResponse {
    private Long evaluationId;
    private Long forecastId;
    private Long storeId;
    private String storeName;
    private Long productId;
    private String productCode;
    private String productName;
    private LocalDate forecastDate;
    private LocalDate forecastEndDate;
    private Integer horizonDays;
    private String method;
    private String methodName;
    private Integer forecastQuantity;
    private Integer actualQuantity;
    private Integer absoluteError;
    private BigDecimal percentageError;
    private LocalDateTime evaluatedAt;
}
