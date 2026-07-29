package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("product")
public class Product {

    @TableId
    private Long id;

    private String productCode;
    private String productName;
    private Long categoryId;
    private String unit;
    private BigDecimal costPrice;
    private BigDecimal salePrice;
    private LocalDate launchDate;
    private Boolean enabled;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
