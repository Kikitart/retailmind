package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.sales.SalesTrendPointResponse;
import com.retailmind.server.entity.SalesDaily;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface SalesDailyMapper extends BaseMapper<SalesDaily> {

    List<SalesTrendPointResponse> selectSalesTrend(
            @Param("storeId") Long storeId,
            @Param("productId") Long productId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
