package com.retailmind.server.dto.transfer;

import lombok.Data;

import java.time.LocalDateTime;

@Data
public class TransferActionLogResponse {
    private Long id;
    private String actionType;
    private String actionTypeName;
    private String fromStatus;
    private String toStatus;
    private Long operatorId;
    private String operatorName;
    private String comment;
    private LocalDateTime createdAt;
}
