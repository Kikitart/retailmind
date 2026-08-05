package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("demand_forecast")
public class DemandForecast {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long storeId;
    private Long productId;
    private LocalDate forecastDate;
    private Integer horizonDays;
    private String method;
    private LocalDate historyStartDate;
    private LocalDate historyEndDate;
    private Integer historyDays;
    private Integer historyTotalQuantity;
    private BigDecimal historyAverageDailySales;
    private BigDecimal forecastDailyAverage;
    private Integer forecastQuantity;
    private Boolean dataSufficient;
    private String calculationDetail;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
