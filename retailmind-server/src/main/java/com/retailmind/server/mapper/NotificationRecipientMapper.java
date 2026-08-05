package com.retailmind.server.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

@Mapper
public interface NotificationRecipientMapper {

    @Select("""
            SELECT u.id
            FROM sys_user u
            INNER JOIN sys_role r ON r.id = u.role_id
            WHERE u.enabled = 1
              AND r.enabled = 1
              AND r.role_code = #{roleCode}
            ORDER BY u.id
            """)
    List<Long> selectEnabledUserIdsByRole(@Param("roleCode") String roleCode);
}
