package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@TableName("scheduled_job_log")
public class ScheduledJobLog {

    @TableId(type = IdType.AUTO)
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
