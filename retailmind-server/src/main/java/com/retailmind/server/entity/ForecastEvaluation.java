package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("forecast_evaluation")
public class ForecastEvaluation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long forecastId;
    private LocalDate actualStartDate;
    private LocalDate actualEndDate;
    private Integer actualQuantity;
    private Integer absoluteError;
    private BigDecimal percentageError;
    private LocalDateTime evaluatedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
