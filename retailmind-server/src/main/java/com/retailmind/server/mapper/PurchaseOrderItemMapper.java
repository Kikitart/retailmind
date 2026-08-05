package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.purchase.PurchaseOrderItemResponse;
import com.retailmind.server.entity.PurchaseOrderItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface PurchaseOrderItemMapper extends BaseMapper<PurchaseOrderItem> {

    List<PurchaseOrderItemResponse> selectOrderItems(@Param("orderId") Long orderId);

    List<PurchaseOrderItem> selectEntitiesForUpdate(@Param("orderId") Long orderId);

    int markAllShipped(@Param("orderId") Long orderId);
}
