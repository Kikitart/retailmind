package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.entity.BusinessEventFailureLog;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BusinessEventFailureLogMapper extends BaseMapper<BusinessEventFailureLog> {
    int insertIgnore(BusinessEventFailureLog failureLog);
}
