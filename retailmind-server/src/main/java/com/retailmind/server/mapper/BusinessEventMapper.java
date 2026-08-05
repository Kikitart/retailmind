package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.entity.BusinessEvent;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface BusinessEventMapper extends BaseMapper<BusinessEvent> {

    List<Long> selectRetryableIds(
            @Param("now") LocalDateTime now,
            @Param("limit") int limit
    );

    int markPublished(
            @Param("id") Long id,
            @Param("publishedAt") LocalDateTime publishedAt
    );

    int markFailed(
            @Param("id") Long id,
            @Param("retryCount") int retryCount,
            @Param("nextRetryAt") LocalDateTime nextRetryAt,
            @Param("errorMessage") String errorMessage
    );
}
