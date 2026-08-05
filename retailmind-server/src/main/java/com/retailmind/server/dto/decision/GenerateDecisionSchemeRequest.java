package com.retailmind.server.dto.decision;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record GenerateDecisionSchemeRequest(

        @NotNull(message = "门店ID不能为空")
        Long storeId,

        Long categoryId,

        String riskType,

        Integer forecastHorizonDays,

        String forecastMethod,

        @NotNull(message = "预算上限不能为空")
        @DecimalMin(value = "0.01", message = "预算上限必须大于0")
        @DecimalMax(value = "999999999999.99", message = "预算上限过大")
        @Digits(integer = 12, fraction = 2, message = "预算上限最多保留2位小数")
        BigDecimal budgetLimit,

        Boolean preferTransfer,

        Boolean onlyHighRisk,

        @Size(max = 500, message = "备注不能超过500个字符")
        String remark
) {
}
