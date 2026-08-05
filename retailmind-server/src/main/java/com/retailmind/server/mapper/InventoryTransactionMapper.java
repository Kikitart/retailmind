package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.transaction.InventoryTransactionResponse;
import com.retailmind.server.entity.InventoryTransaction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;

@Mapper
public interface InventoryTransactionMapper extends BaseMapper<InventoryTransaction> {

    IPage<InventoryTransactionResponse> selectTransactionPage(
            Page<InventoryTransactionResponse> page,
            @Param("storeId") Long storeId,
            @Param("productId") Long productId,
            @Param("transactionType") String transactionType,
            @Param("businessType") String businessType,
            @Param("businessId") Long businessId,
            @Param("keyword") String keyword,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    InventoryTransactionResponse selectTransactionDetail(@Param("id") Long id);

    InventoryTransaction selectByIdempotencyKey(
            @Param("idempotencyKey") String idempotencyKey
    );
}
