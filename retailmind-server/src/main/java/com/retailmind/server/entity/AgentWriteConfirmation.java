package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("agent_write_confirmation")
public class AgentWriteConfirmation {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long taskId;
    private Long userId;
    private String toolName;
    private String idempotencyKey;
    private String requestJson;
    private String summary;
    private String status;
    private String resultBusinessType;
    private Long resultBusinessId;
    private LocalDateTime confirmedAt;
    private LocalDateTime executedAt;
    private LocalDateTime rejectedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
