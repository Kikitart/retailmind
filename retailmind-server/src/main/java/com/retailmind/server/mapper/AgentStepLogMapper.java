package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.entity.AgentStepLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AgentStepLogMapper extends BaseMapper<AgentStepLog> {

    @Select("""
            SELECT COALESCE(MAX(step_no), 0)
            FROM agent_step_log
            WHERE task_id = #{taskId}
            """)
    int selectMaxStepNo(@Param("taskId") Long taskId);
}
