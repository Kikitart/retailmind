package com.retailmind.server.dto.transfer;

import lombok.Builder;
import lombok.Getter;

@Getter
@Builder
public class TransferSuggestionItemResponse {
    private Long sourceStoreId;
    private String sourceStoreName;
    private String sourceCity;
    private Boolean sameCity;
    private String sourceRiskType;
    private String sourceRiskTypeName;
    private Integer currentQuantity;
    private Integer reservedQuantity;
    private Integer protectedQuantity;
    private Integer transferableQuantity;
    private Integer allocatedQuantity;
    private Integer packSize;
    private String allocationReason;
}
