package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("agent_step_log")
public class AgentStepLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long taskId;
    private Integer stepNo;
    private String nodeName;
    private String stepType;
    private String status;
    private String requestJson;
    private String responseJson;
    private String errorCode;
    private String errorMessage;
    private LocalDateTime startedAt;
    private LocalDateTime finishedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
