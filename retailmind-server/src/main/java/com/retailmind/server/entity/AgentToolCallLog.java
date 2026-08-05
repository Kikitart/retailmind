package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("agent_tool_call_log")
public class AgentToolCallLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long taskId;
    private Long stepId;
    private Long userId;
    private String toolName;
    private String toolCategory;
    private String status;
    private String idempotencyKey;
    private String requestJson;
    private String responseJson;
    private String errorCode;
    private String errorMessage;
    private Long durationMs;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
