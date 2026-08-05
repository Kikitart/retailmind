package com.retailmind.server.mapper;

import com.retailmind.server.dto.inventory.InventoryRiskSourceRow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface InventoryRiskMapper {

    List<InventoryRiskSourceRow> selectRiskSources(
            @Param("last7StartDate") LocalDate last7StartDate,
            @Param("last14StartDate") LocalDate last14StartDate,
            @Param("last30StartDate") LocalDate last30StartDate,
            @Param("endDate") LocalDate endDate,
            @Param("storeId") Long storeId,
            @Param("categoryId") Long categoryId,
            @Param("keyword") String keyword
    );

    InventoryRiskSourceRow selectRiskSourceDetail(
            @Param("last7StartDate") LocalDate last7StartDate,
            @Param("last14StartDate") LocalDate last14StartDate,
            @Param("last30StartDate") LocalDate last30StartDate,
            @Param("endDate") LocalDate endDate,
            @Param("storeId") Long storeId,
            @Param("productId") Long productId
    );
}
