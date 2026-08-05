package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.transfer.TransferActionLogResponse;
import com.retailmind.server.entity.TransferActionLog;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface TransferActionLogMapper extends BaseMapper<TransferActionLog> {

    List<TransferActionLogResponse> selectOrderLogs(@Param("orderId") Long orderId);
}
