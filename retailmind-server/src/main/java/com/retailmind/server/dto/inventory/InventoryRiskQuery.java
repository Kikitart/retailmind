package com.retailmind.server.dto.inventory;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Data;

@Data
public class InventoryRiskQuery {

    @Min(value = 1, message = "页码不能小于1")
    private int page = 1;

    @Min(value = 1, message = "每页数量不能小于1")
    @Max(value = 100, message = "每页数量不能超过100")
    private int size = 20;

    private Long storeId;
    private Long categoryId;

    /** 兼容旧版筛选：HIGH、MEDIUM、LOW、NO_SALES。 */
    private String riskLevel;

    /** 新版风险类型：STOCKOUT、LOW_STOCK、NORMAL、OVERSTOCK、NO_SALES。 */
    private String riskType;

    /** 新版严重程度：HIGH、MEDIUM、LOW。 */
    private String severity;

    /** MOVING_AVERAGE 或 WEIGHTED_MOVING_AVERAGE，默认移动平均。 */
    private String forecastMethod;

    /** 仅支持7或14，默认7。 */
    private Integer horizonDays;

    private String keyword;
}
