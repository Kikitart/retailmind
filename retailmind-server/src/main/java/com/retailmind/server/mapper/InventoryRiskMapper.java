package com.retailmind.server.mapper;

import com.retailmind.server.dto.inventory.InventoryRiskSourceRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface InventoryRiskMapper {

    List<InventoryRiskSourceRow> selectRiskSources(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("storeId") Long storeId,
            @Param("categoryId") Long categoryId,
            @Param("keyword") String keyword
    );

    InventoryRiskSourceRow selectRiskSourceDetail(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("storeId") Long storeId,
            @Param("productId") Long productId
    );
}
