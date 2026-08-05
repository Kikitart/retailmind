package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.entity.DemandForecast;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

@Mapper
public interface DemandForecastMapper extends BaseMapper<DemandForecast> {

    @Select("""
            SELECT df.id
            FROM demand_forecast df
            LEFT JOIN forecast_evaluation fe ON fe.forecast_id = df.id
            WHERE fe.id IS NULL
              AND DATE_ADD(df.forecast_date, INTERVAL df.horizon_days DAY) <= #{today}
            ORDER BY df.forecast_date ASC, df.id ASC
            LIMIT #{limit}
            """)
    List<Long> selectDueUnevaluatedIds(
            @Param("today") LocalDate today,
            @Param("limit") int limit
    );
}
