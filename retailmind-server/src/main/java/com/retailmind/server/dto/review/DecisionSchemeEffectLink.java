package com.retailmind.server.dto.review;

import lombok.Data;

@Data
public class DecisionSchemeEffectLink {
    private Long schemeId;
    private String schemeNo;
    private Long decisionItemId;
    private Integer transferQuantity;
    private Integer purchaseQuantity;
}
