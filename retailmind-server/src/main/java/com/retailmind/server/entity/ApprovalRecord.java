package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("approval_record")
public class ApprovalRecord {

    @TableId(type = IdType.ASSIGN_ID)
    private Long id;

    private Long planId;
    private Long operatorId;
    private String actionType;
    private String opinion;
    private LocalDateTime createdAt;
}
