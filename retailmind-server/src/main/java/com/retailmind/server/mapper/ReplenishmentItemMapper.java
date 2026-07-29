package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.replenishment.ReplenishmentItemResponse;
import com.retailmind.server.entity.ReplenishmentItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ReplenishmentItemMapper extends BaseMapper<ReplenishmentItem> {

    List<ReplenishmentItemResponse> selectPlanItems(
            @Param("planId") Long planId
    );

    int approveAllByPlanId(@Param("planId") Long planId);

    int rejectAllByPlanId(@Param("planId") Long planId);
}
