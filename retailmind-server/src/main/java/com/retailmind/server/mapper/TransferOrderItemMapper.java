package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.transfer.TransferOrderItemResponse;
import com.retailmind.server.entity.TransferOrderItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TransferOrderItemMapper extends BaseMapper<TransferOrderItem> {

    List<TransferOrderItemResponse> selectOrderItems(@Param("orderId") Long orderId);

    Integer selectCommittedIncomingQuantity(
            @Param("targetStoreId") Long targetStoreId,
            @Param("productId") Long productId,
            @Param("excludeOrderId") Long excludeOrderId
    );
}
