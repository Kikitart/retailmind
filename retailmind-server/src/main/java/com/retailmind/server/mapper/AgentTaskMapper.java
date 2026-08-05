package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.entity.AgentTask;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AgentTaskMapper extends BaseMapper<AgentTask> {

    @Select("""
            SELECT *
            FROM agent_task
            WHERE id = #{taskId}
            FOR UPDATE
            """)
    AgentTask selectForUpdate(@Param("taskId") Long taskId);
}
