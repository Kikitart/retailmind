package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.dto.purchase.InboundRecordResponse;
import com.retailmind.server.entity.InboundRecord;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.util.List;

@Mapper
public interface InboundRecordMapper extends BaseMapper<InboundRecord> {

    InboundRecord selectByIdempotencyKey(@Param("idempotencyKey") String idempotencyKey);

    List<InboundRecordResponse> selectOrderRecords(@Param("orderId") Long orderId);
}
