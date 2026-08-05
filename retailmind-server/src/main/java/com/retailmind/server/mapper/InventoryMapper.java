package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.entity.Inventory;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface InventoryMapper extends BaseMapper<Inventory> {

    @Select("""
            SELECT *
            FROM inventory
            WHERE store_id = #{storeId}
              AND product_id = #{productId}
            FOR UPDATE
            """)
    Inventory selectForUpdate(
            @Param("storeId") Long storeId,
            @Param("productId") Long productId
    );
}
