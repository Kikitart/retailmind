package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("decision_transfer_allocation")
public class DecisionTransferAllocation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long schemeId;
    private Long decisionItemId;
    private Long productId;
    private Long sourceStoreId;
    private Long targetStoreId;
    private Integer allocatedQuantity;
    private Integer packSize;
    private String sourceRiskType;
    private Integer sourceCurrentQuantitySnapshot;
    private Integer sourceReservedQuantitySnapshot;
    private Integer sourceProtectedQuantity;
    private Integer sourceTransferableQuantity;
    private Boolean sameCity;
    private String allocationReason;
    private String calcSnapshot;
    private LocalDateTime createdAt;
}
