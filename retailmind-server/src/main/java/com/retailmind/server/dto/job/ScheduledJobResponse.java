package com.retailmind.server.dto.job;

import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
public class ScheduledJobResponse {
    private Long id;
    private String jobName;
    private LocalDate businessDate;
    private String triggerType;
    private String status;
    private Integer totalCount;
    private Integer successCount;
    private Integer failureCount;
    private String resultSummary;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
