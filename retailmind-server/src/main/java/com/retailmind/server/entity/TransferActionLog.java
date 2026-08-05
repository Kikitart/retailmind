package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("transfer_action_log")
public class TransferActionLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long transferOrderId;
    private String actionType;
    private String fromStatus;
    private String toStatus;
    private Long operatorId;
    private String comment;
    private LocalDateTime createdAt;
}
