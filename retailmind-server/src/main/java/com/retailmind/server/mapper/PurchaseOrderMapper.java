package com.retailmind.server.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.dto.purchase.PurchaseOrderListItemResponse;
import com.retailmind.server.entity.PurchaseOrder;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Mapper
public interface PurchaseOrderMapper extends BaseMapper<PurchaseOrder> {

    IPage<PurchaseOrderListItemResponse> selectOrderPage(
            Page<PurchaseOrderListItemResponse> page,
            @Param("keyword") String keyword,
            @Param("replenishmentPlanId") Long replenishmentPlanId,
            @Param("storeId") Long storeId,
            @Param("supplierId") Long supplierId,
            @Param("status") String status,
            @Param("planCreatedBy") Long planCreatedBy,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    PurchaseOrderListItemResponse selectOrderHeader(@Param("orderId") Long orderId);

    List<PurchaseOrder> selectByReplenishmentPlanId(
            @Param("replenishmentPlanId") Long replenishmentPlanId
    );

    @Select("""
            SELECT *
            FROM purchase_order
            WHERE id = #{orderId}
            FOR UPDATE
            """)
    PurchaseOrder selectForUpdate(@Param("orderId") Long orderId);

    int confirmIfCreated(
            @Param("orderId") Long orderId,
            @Param("confirmedBy") Long confirmedBy,
            @Param("supplierConfirmationNo") String supplierConfirmationNo,
            @Param("expectedArrivalDate") LocalDate expectedArrivalDate,
            @Param("remark") String remark,
            @Param("confirmedAt") LocalDateTime confirmedAt
    );

    int shipIfConfirmed(
            @Param("orderId") Long orderId,
            @Param("shipmentNo") String shipmentNo,
            @Param("remark") String remark,
            @Param("shippedAt") LocalDateTime shippedAt
    );

    int updateReceiptIfReceivable(
            @Param("orderId") Long orderId,
            @Param("targetStatus") String targetStatus,
            @Param("receivedQuantity") Integer receivedQuantity,
            @Param("receivedAt") LocalDateTime receivedAt
    );

    int cancelIfNotShipped(
            @Param("orderId") Long orderId,
            @Param("cancelledBy") Long cancelledBy,
            @Param("remark") String remark,
            @Param("cancelledAt") LocalDateTime cancelledAt
    );
}
