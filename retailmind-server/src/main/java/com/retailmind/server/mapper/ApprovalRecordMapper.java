package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.replenishment.ApprovalRecordResponse;
import com.retailmind.server.entity.ApprovalRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface ApprovalRecordMapper extends BaseMapper<ApprovalRecord> {

    List<ApprovalRecordResponse> selectPlanApprovalRecords(
            @Param("planId") Long planId
    );
}
