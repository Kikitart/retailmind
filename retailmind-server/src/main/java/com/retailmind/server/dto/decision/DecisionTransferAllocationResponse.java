package com.retailmind.server.dto.decision;

import lombok.Data;

@Data
public class DecisionTransferAllocationResponse {
    private Long id;
    private Long decisionItemId;
    private Long sourceStoreId;
    private String sourceStoreName;
    private String sourceCity;
    private Long targetStoreId;
    private Integer allocatedQuantity;
    private Integer packSize;
    private String sourceRiskType;
    private String sourceRiskTypeName;
    private Integer sourceCurrentQuantitySnapshot;
    private Integer sourceReservedQuantitySnapshot;
    private Integer sourceProtectedQuantity;
    private Integer sourceTransferableQuantity;
    private Boolean sameCity;
    private String allocationReason;
}
