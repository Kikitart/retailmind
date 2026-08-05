package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.entity.AgentWriteConfirmation;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AgentWriteConfirmationMapper extends BaseMapper<AgentWriteConfirmation> {

    @Select("""
            SELECT *
            FROM agent_write_confirmation
            WHERE id = #{confirmationId}
            FOR UPDATE
            """)
    AgentWriteConfirmation selectForUpdate(@Param("confirmationId") Long confirmationId);
}
