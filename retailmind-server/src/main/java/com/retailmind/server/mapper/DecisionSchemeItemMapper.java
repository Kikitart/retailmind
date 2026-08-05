package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.decision.DecisionSchemeItemResponse;
import com.retailmind.server.entity.DecisionSchemeItem;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface DecisionSchemeItemMapper extends BaseMapper<DecisionSchemeItem> {

    List<DecisionSchemeItemResponse> selectSchemeItems(
            @Param("schemeId") Long schemeId
    );
}
