package com.retailmind.server.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.retailmind.server.common.enums.BusinessEventStatus;
import com.retailmind.server.common.enums.NotificationLevel;
import com.retailmind.server.entity.BusinessEvent;
import com.retailmind.server.entity.PurchaseOrder;
import com.retailmind.server.entity.ReplenishmentPlan;
import com.retailmind.server.event.BusinessEventMessage;
import com.retailmind.server.mapper.BusinessEventMapper;
import com.retailmind.server.mapper.NotificationRecipientMapper;
import com.retailmind.server.mapper.ReplenishmentPlanMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static com.retailmind.server.config.RetailMindRabbitConfig.BUSINESS_EXCHANGE;

@Slf4j
@Service
@RequiredArgsConstructor
public class BusinessEventPublisher {

    private static final int MAX_OUTBOX_RETRY = 10;

    private final BusinessEventMapper businessEventMapper;
    private final NotificationRecipientMapper notificationRecipientMapper;
    private final ReplenishmentPlanMapper replenishmentPlanMapper;
    private final RabbitTemplate rabbitTemplate;
    private final ObjectMapper objectMapper;

    public String publishPlanSubmitted(ReplenishmentPlan plan) {
        return enqueue(
                "plan.submitted",
                "REPLENISHMENT_PLAN",
                plan.getId(),
                notificationRecipientMapper.selectEnabledUserIdsByRole("PURCHASER"),
                "新的补货计划待审批",
                "补货计划 " + plan.getPlanNo() + " 已提交，请及时审批。",
                NotificationLevel.WARNING,
                Map.of(
                        "planId", plan.getId(),
                        "planNo", plan.getPlanNo(),
                        "storeId", plan.getStoreId(),
                        "createdBy", plan.getCreatedBy()
                )
        );
    }

    public String publishPlanApproved(ReplenishmentPlan plan) {
        return enqueue(
                "plan.approved",
                "REPLENISHMENT_PLAN",
                plan.getId(),
                List.of(plan.getCreatedBy()),
                "补货计划审批通过",
                "补货计划 " + plan.getPlanNo() + " 已审批通过。",
                NotificationLevel.SUCCESS,
                Map.of(
                        "planId", plan.getId(),
                        "planNo", plan.getPlanNo(),
                        "storeId", plan.getStoreId()
                )
        );
    }

    public String publishPlanRejected(ReplenishmentPlan plan) {
        return enqueue(
                "plan.rejected",
                "REPLENISHMENT_PLAN",
                plan.getId(),
                List.of(plan.getCreatedBy()),
                "补货计划被驳回",
                "补货计划 " + plan.getPlanNo() + " 已被驳回，请查看审批意见。",
                NotificationLevel.ERROR,
                Map.of(
                        "planId", plan.getId(),
                        "planNo", plan.getPlanNo(),
                        "storeId", plan.getStoreId()
                )
        );
    }

    public String publishPurchaseShipped(PurchaseOrder order) {
        ReplenishmentPlan plan = replenishmentPlanMapper.selectById(order.getReplenishmentPlanId());
        List<Long> recipients = plan == null
                ? notificationRecipientMapper.selectEnabledUserIdsByRole("PURCHASER")
                : List.of(plan.getCreatedBy());
        return enqueue(
                "purchase.shipped",
                "PURCHASE_ORDER",
                order.getId(),
                recipients,
                "采购单已发货",
                "采购单 " + order.getPurchaseNo() + " 已发货，库存已转为在途。",
                NotificationLevel.INFO,
                Map.of(
                        "purchaseOrderId", order.getId(),
                        "purchaseNo", order.getPurchaseNo(),
                        "replenishmentPlanId", order.getReplenishmentPlanId(),
                        "storeId", order.getStoreId(),
                        "supplierId", order.getSupplierId(),
                        "totalQuantity", order.getTotalQuantity()
                )
        );
    }

    public String publishPurchaseReceived(PurchaseOrder order, int currentReceiptQuantity) {
        ReplenishmentPlan plan = replenishmentPlanMapper.selectById(order.getReplenishmentPlanId());
        List<Long> recipients = plan == null
                ? notificationRecipientMapper.selectEnabledUserIdsByRole("PURCHASER")
                : List.of(plan.getCreatedBy());
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("purchaseOrderId", order.getId());
        data.put("purchaseNo", order.getPurchaseNo());
        data.put("replenishmentPlanId", order.getReplenishmentPlanId());
        data.put("storeId", order.getStoreId());
        data.put("supplierId", order.getSupplierId());
        data.put("currentReceiptQuantity", currentReceiptQuantity);
        return enqueue(
                "purchase.received",
                "PURCHASE_ORDER",
                order.getId(),
                recipients,
                "采购到货已入库",
                "采购单 " + order.getPurchaseNo() + " 本次到货 "
                        + currentReceiptQuantity + " 件，库存已更新。",
                NotificationLevel.SUCCESS,
                data
        );
    }

    public String publishInventoryRiskDetected(
            LocalDate snapshotDate,
            long stockoutCount,
            long lowStockCount,
            long highSeverityCount
    ) {
        List<Long> recipients = notificationRecipientMapper.selectEnabledUserIdsByRole("OPERATOR");
        return enqueue(
                "inventory.risk_detected",
                "INVENTORY_RISK_SNAPSHOT",
                null,
                recipients,
                "库存风险扫描完成",
                "扫描发现即将缺货 " + stockoutCount + " 项、低库存 "
                        + lowStockCount + " 项，其中高严重程度 " + highSeverityCount + " 项。",
                stockoutCount > 0 ? NotificationLevel.ERROR : NotificationLevel.WARNING,
                Map.of(
                        "snapshotDate", snapshotDate.toString(),
                        "stockoutCount", stockoutCount,
                        "lowStockCount", lowStockCount,
                        "highSeverityCount", highSeverityCount
                )
        );
    }

    public String publishForecastCompleted(
            LocalDate businessDate,
            int successCount,
            int failureCount
    ) {
        return enqueue(
                "forecast.completed",
                "DEMAND_FORECAST_JOB",
                null,
                notificationRecipientMapper.selectEnabledUserIdsByRole("OPERATOR"),
                "需求预测任务完成",
                "需求预测生成成功 " + successCount + " 条，失败 " + failureCount + " 条。",
                failureCount == 0 ? NotificationLevel.SUCCESS : NotificationLevel.WARNING,
                Map.of(
                        "businessDate", businessDate.toString(),
                        "successCount", successCount,
                        "failureCount", failureCount
                )
        );
    }

    public String enqueue(
            String eventType,
            String aggregateType,
            Long aggregateId,
            List<Long> recipientUserIds,
            String title,
            String content,
            NotificationLevel level,
            Map<String, Object> data
    ) {
        String eventId = UUID.randomUUID().toString();
        LocalDateTime occurredAt = LocalDateTime.now();
        BusinessEventMessage message = new BusinessEventMessage(
                eventId,
                eventType,
                aggregateType,
                aggregateId,
                recipientUserIds == null ? List.of() : recipientUserIds,
                title,
                content,
                level.name(),
                data == null ? Map.of() : data,
                occurredAt
        );

        BusinessEvent event = new BusinessEvent();
        event.setEventId(eventId);
        event.setEventType(eventType);
        event.setAggregateType(aggregateType);
        event.setAggregateId(aggregateId);
        event.setRoutingKey(eventType);
        event.setPayloadJson(writeJson(message));
        event.setStatus(BusinessEventStatus.PENDING.name());
        event.setRetryCount(0);
        event.setCreatedAt(occurredAt);
        event.setUpdatedAt(occurredAt);
        businessEventMapper.insert(event);

        Runnable publishTask = () -> publishById(event.getId());
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new TransactionSynchronization() {
                        @Override
                        public void afterCommit() {
                            publishTask.run();
                        }
                    }
            );
        } else {
            publishTask.run();
        }
        return eventId;
    }

    @Scheduled(fixedDelayString = "${retailmind.phase6.outbox-retry-delay-ms:60000}")
    public void retryPendingEvents() {
        List<Long> ids = businessEventMapper.selectRetryableIds(LocalDateTime.now(), 100);
        ids.forEach(this::publishById);
    }

    public void publishById(Long id) {
        BusinessEvent event = businessEventMapper.selectById(id);
        if (event == null || BusinessEventStatus.PUBLISHED.name().equals(event.getStatus())) {
            return;
        }
        try {
            BusinessEventMessage message = objectMapper.readValue(
                    event.getPayloadJson(),
                    BusinessEventMessage.class
            );
            rabbitTemplate.convertAndSend(
                    BUSINESS_EXCHANGE,
                    event.getRoutingKey(),
                    message
            );
            businessEventMapper.markPublished(id, LocalDateTime.now());
        } catch (Exception exception) {
            int retryCount = valueOrZero(event.getRetryCount()) + 1;
            LocalDateTime nextRetryAt = LocalDateTime.now()
                    .plusSeconds(Math.min(300L, 10L * retryCount));
            businessEventMapper.markFailed(
                    id,
                    Math.min(retryCount, MAX_OUTBOX_RETRY),
                    nextRetryAt,
                    truncate(exception.getMessage(), 1000)
            );
            log.warn("Business event publish failed: id={}, eventType={}, retry={}",
                    id, event.getEventType(), retryCount, exception);
        }
    }

    private String writeJson(Object value) {
        try {
            return objectMapper.writeValueAsString(value);
        } catch (JsonProcessingException exception) {
            throw new IllegalStateException("业务事件序列化失败", exception);
        }
    }

    private int valueOrZero(Integer value) {
        return value == null ? 0 : value;
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "未知错误";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
