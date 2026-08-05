package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.retailmind.server.entity.InventoryRiskSnapshot;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface InventoryRiskSnapshotMapper extends BaseMapper<InventoryRiskSnapshot> {
    int upsert(InventoryRiskSnapshot snapshot);
}
