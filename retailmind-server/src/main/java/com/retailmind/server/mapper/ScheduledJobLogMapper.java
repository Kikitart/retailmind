package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.job.ScheduledJobResponse;
import com.retailmind.server.entity.ScheduledJobLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;

@Mapper
public interface ScheduledJobLogMapper extends BaseMapper<ScheduledJobLog> {

    @Select("""
            SELECT * FROM scheduled_job_log
            WHERE job_name = #{jobName} AND business_date = #{businessDate}
            LIMIT 1
            """)
    ScheduledJobLog selectByNaturalKey(
            @Param("jobName") String jobName,
            @Param("businessDate") LocalDate businessDate
    );

    IPage<ScheduledJobResponse> selectJobPage(
            Page<ScheduledJobResponse> page,
            @Param("jobName") String jobName,
            @Param("status") String status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );
}
