package com.retailmind.server.common.enums;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum AgentToolName {
    QUERY_INVENTORY_RISK("query_inventory_risk", AgentToolCategory.READ),
    QUERY_STORE_INVENTORY("query_store_inventory", AgentToolCategory.READ),
    QUERY_PRODUCT_SALES("query_product_sales", AgentToolCategory.READ),
    QUERY_SUPPLIER_RULE("query_supplier_rule", AgentToolCategory.READ),
    CALCULATE_REPLENISHMENT("calculate_replenishment", AgentToolCategory.READ),
    GET_REPLENISHMENT_DETAIL("get_replenishment_detail", AgentToolCategory.READ),
    CREATE_REPLENISHMENT_DRAFT("create_replenishment_draft", AgentToolCategory.WRITE);

    private final String code;
    private final AgentToolCategory category;
}
