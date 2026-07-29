package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("sales_daily")
public class SalesDaily {

    @TableId
    private Long id;

    private Long storeId;
    private Long productId;
    private LocalDate saleDate;
    private Integer saleQuantity;
    private BigDecimal saleAmount;
    private LocalDateTime createdAt;
}
