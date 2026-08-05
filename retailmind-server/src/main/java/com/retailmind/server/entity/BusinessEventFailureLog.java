package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("business_event_failure_log")
public class BusinessEventFailureLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String eventId;
    private String eventType;
    private String queueName;
    private Integer retryCount;
    private String errorMessage;
    private String payloadJson;
    private LocalDateTime failedAt;
    private LocalDateTime createdAt;
}
