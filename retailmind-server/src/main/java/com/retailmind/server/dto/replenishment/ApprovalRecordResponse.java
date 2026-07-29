package com.retailmind.server.dto.replenishment;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class ApprovalRecordResponse {

    private Long id;
    private Long operatorId;
    private String operatorUsername;
    private String operatorName;

    private String actionType;
    private String actionName;

    private String opinion;
    private LocalDateTime createdAt;
}
