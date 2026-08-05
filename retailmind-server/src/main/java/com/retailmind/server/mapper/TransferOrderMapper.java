package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.transfer.TransferOrderListItemResponse;
import com.retailmind.server.entity.TransferOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Mapper
public interface TransferOrderMapper extends BaseMapper<TransferOrder> {

    IPage<TransferOrderListItemResponse> selectOrderPage(
            Page<TransferOrderListItemResponse> page,
            @Param("keyword") String keyword,
            @Param("sourceStoreId") Long sourceStoreId,
            @Param("targetStoreId") Long targetStoreId,
            @Param("createdBy") Long createdBy,
            @Param("status") String status,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    TransferOrderListItemResponse selectOrderHeader(@Param("orderId") Long orderId);

    TransferOrder selectForUpdate(@Param("orderId") Long orderId);

    int submitIfDraft(
            @Param("orderId") Long orderId,
            @Param("submittedAt") LocalDateTime submittedAt
    );

    int approveIfPending(
            @Param("orderId") Long orderId,
            @Param("approvedBy") Long approvedBy,
            @Param("comment") String comment,
            @Param("approvedAt") LocalDateTime approvedAt
    );

    int rejectIfPending(
            @Param("orderId") Long orderId,
            @Param("approvedBy") Long approvedBy,
            @Param("comment") String comment,
            @Param("approvedAt") LocalDateTime approvedAt
    );

    int shipIfApproved(
            @Param("orderId") Long orderId,
            @Param("shippedAt") LocalDateTime shippedAt
    );

    int completeIfInTransit(
            @Param("orderId") Long orderId,
            @Param("receivedAt") LocalDateTime receivedAt
    );

    int cancelIfDraftOrPending(@Param("orderId") Long orderId);
}
