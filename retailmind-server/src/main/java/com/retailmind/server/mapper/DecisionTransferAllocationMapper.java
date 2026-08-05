package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.decision.DecisionTransferAllocationResponse;
import com.retailmind.server.entity.DecisionTransferAllocation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DecisionTransferAllocationMapper extends BaseMapper<DecisionTransferAllocation> {

    List<DecisionTransferAllocationResponse> selectBySchemeId(
            @Param("schemeId") Long schemeId
    );
}
