package com.retailmind.server.entity;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("inventory")
public class Inventory {

    @TableId
    private Long id;

    private Long storeId;
    private Long productId;
    private Integer currentQuantity;
    private Integer inTransitQuantity;
    private Integer reservedQuantity;
    private LocalDateTime updatedAt;
}
