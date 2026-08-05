package com.retailmind.server.dto.review;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;
import org.springframework.format.annotation.DateTimeFormat;

import java.time.LocalDate;

@Data
public class ReplenishmentEffectQuery {

    @Min(value = 1, message = "page必须大于等于1")
    private long page = 1;

    @Min(value = 1, message = "size必须大于等于1")
    @Max(value = 100, message = "size不能超过100")
    private long size = 20;

    private Long replenishmentPlanId;
    private Long storeId;
    private Long productId;
    private String reviewStatus;
    private Boolean stillShortage;
    private Boolean overstock;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate startDate;

    @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
    private LocalDate endDate;
}
