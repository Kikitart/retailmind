package com.retailmind.server.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.retailmind.server.common.api.PageResponse;
import com.retailmind.server.common.enums.InventoryRiskSeverity;
import com.retailmind.server.common.enums.InventoryRiskType;
import com.retailmind.server.common.enums.ResultCode;
import com.retailmind.server.common.enums.ScheduledJobStatus;
import com.retailmind.server.common.exception.BusinessException;
import com.retailmind.server.dto.forecast.DemandForecastCalculateRequest;
import com.retailmind.server.dto.inventory.InventoryRiskItemResponse;
import com.retailmind.server.dto.inventory.InventoryRiskPageResponse;
import com.retailmind.server.dto.inventory.InventoryRiskQuery;
import com.retailmind.server.dto.job.ScheduledJobQuery;
import com.retailmind.server.dto.job.ScheduledJobResponse;
import com.retailmind.server.domain.job.ScheduledJobOutcomeRules;
import com.retailmind.server.entity.InventoryRiskSnapshot;
import com.retailmind.server.entity.Product;
import com.retailmind.server.entity.ScheduledJobLog;
import com.retailmind.server.entity.Store;
import com.retailmind.server.mapper.DemandForecastMapper;
import com.retailmind.server.mapper.InventoryRiskSnapshotMapper;
import com.retailmind.server.mapper.ProductMapper;
import com.retailmind.server.mapper.ScheduledJobLogMapper;
import com.retailmind.server.mapper.StoreMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Slf4j
@Service
@RequiredArgsConstructor
public class ScheduledJobService {

    public static final String JOB_DEMAND_FORECAST = "DAILY_DEMAND_FORECAST";
    public static final String JOB_INVENTORY_RISK = "DAILY_INVENTORY_RISK_SCAN";
    public static final String JOB_FORECAST_EVALUATION = "DAILY_FORECAST_EVALUATION";

    private final ScheduledJobLogMapper scheduledJobLogMapper;
    private final StoreMapper storeMapper;
    private final ProductMapper productMapper;
    private final DemandForecastMapper demandForecastMapper;
    private final InventoryRiskSnapshotMapper inventoryRiskSnapshotMapper;
    private final DemandForecastService demandForecastService;
    private final InventoryRiskService inventoryRiskService;
    private final BusinessEventPublisher businessEventPublisher;
    private final ScheduledJobOutcomeRules outcomeRules;

    @Value("${retailmind.phase6.scheduling-enabled:true}")
    private boolean schedulingEnabled;

    @Scheduled(
            cron = "${retailmind.phase6.forecast-cron:0 30 1 * * *}",
            zone = "Asia/Shanghai"
    )
    public void scheduledDemandForecast() {
        if (schedulingEnabled) {
            runDemandForecast(LocalDate.now(), "SCHEDULED");
        }
    }

    @Scheduled(
            cron = "${retailmind.phase6.risk-scan-cron:0 30 2 * * *}",
            zone = "Asia/Shanghai"
    )
    public void scheduledRiskScan() {
        if (schedulingEnabled) {
            runInventoryRiskScan(LocalDate.now(), "SCHEDULED");
        }
    }

    @Scheduled(
            cron = "${retailmind.phase6.evaluation-cron:0 30 3 * * *}",
            zone = "Asia/Shanghai"
    )
    public void scheduledForecastEvaluation() {
        if (schedulingEnabled) {
            runForecastEvaluation(LocalDate.now(), "SCHEDULED");
        }
    }

    public synchronized ScheduledJobResponse runDemandForecast(
            LocalDate businessDate,
            String triggerType
    ) {
        LocalDate date = businessDate == null ? LocalDate.now() : businessDate;
        ScheduledJobLog job = startJob(JOB_DEMAND_FORECAST, date, triggerType);
        if (isReusableSuccess(job)) {
            return toResponse(job);
        }

        int total = 0;
        int success = 0;
        int failure = 0;
        String lastError = null;
        try {
            List<Store> stores = storeMapper.selectList(
                    new LambdaQueryWrapper<Store>()
                            .eq(Store::getEnabled, true)
                            .orderByAsc(Store::getId)
            );
            List<Product> products = productMapper.selectList(
                    new LambdaQueryWrapper<Product>()
                            .eq(Product::getEnabled, true)
                            .orderByAsc(Product::getId)
            );
            int[] horizons = {7, 14};
            String[] methods = {"MOVING_AVERAGE", "WEIGHTED_MOVING_AVERAGE"};
            total = stores.size() * products.size() * horizons.length * methods.length;

            for (Store store : stores) {
                for (Product product : products) {
                    for (int horizon : horizons) {
                        for (String method : methods) {
                            try {
                                demandForecastService.calculateAndSave(
                                        new DemandForecastCalculateRequest(
                                                store.getId(),
                                                product.getId(),
                                                date.plusDays(1),
                                                horizon,
                                                method
                                        )
                                );
                                success++;
                            } catch (Exception exception) {
                                failure++;
                                lastError = truncate(exception.getMessage(), 1000);
                                log.warn(
                                        "Daily forecast failed: storeId={}, productId={}, horizon={}, method={}",
                                        store.getId(), product.getId(), horizon, method, exception
                                );
                            }
                        }
                    }
                }
            }
            finishJob(
                    job,
                    total,
                    success,
                    failure,
                    "已生成未来7/14天的移动平均与加权移动平均预测",
                    lastError
            );
            businessEventPublisher.publishForecastCompleted(date, success, failure);
            return toResponse(job);
        } catch (Exception exception) {
            failJob(job, total, success, failure, exception);
            return toResponse(job);
        }
    }

    public synchronized ScheduledJobResponse runInventoryRiskScan(
            LocalDate businessDate,
            String triggerType
    ) {
        LocalDate date = businessDate == null ? LocalDate.now() : businessDate;
        ScheduledJobLog job = startJob(JOB_INVENTORY_RISK, date, triggerType);
        if (isReusableSuccess(job)) {
            return toResponse(job);
        }

        int total = 0;
        int success = 0;
        int failure = 0;
        String lastError = null;
        long stockout = 0;
        long lowStock = 0;
        long highSeverity = 0;
        try {
            InventoryRiskQuery query = new InventoryRiskQuery();
            query.setPage(1);
            query.setSize(10_000);
            query.setHorizonDays(7);
            query.setForecastMethod("MOVING_AVERAGE");
            InventoryRiskPageResponse result = inventoryRiskService.queryRisks(query);
            List<InventoryRiskItemResponse> items = result.page().records();
            total = items.size();
            LocalDateTime now = LocalDateTime.now();

            for (InventoryRiskItemResponse item : items) {
                try {
                    InventoryRiskSnapshot snapshot = new InventoryRiskSnapshot();
                    snapshot.setSnapshotDate(date);
                    snapshot.setStoreId(item.getStoreId());
                    snapshot.setProductId(item.getProductId());
                    snapshot.setRiskType(item.getRiskType().name());
                    snapshot.setSeverity(item.getSeverity().name());
                    snapshot.setAvailableQuantity(item.getAvailableQuantity());
                    snapshot.setForecastDemand(item.getForecastDemand());
                    snapshot.setExpectedStockAtHorizon(item.getExpectedStockAtHorizon());
                    snapshot.setSuggestedQuantity(item.getFinalReplenishmentQuantity());
                    snapshot.setRiskReason(item.getRiskReason());
                    snapshot.setCreatedAt(now);
                    snapshot.setUpdatedAt(now);
                    inventoryRiskSnapshotMapper.upsert(snapshot);
                    success++;
                    if (item.getRiskType() == InventoryRiskType.STOCKOUT) {
                        stockout++;
                    }
                    if (item.getRiskType() == InventoryRiskType.LOW_STOCK) {
                        lowStock++;
                    }
                    if (item.getSeverity() == InventoryRiskSeverity.HIGH) {
                        highSeverity++;
                    }
                } catch (Exception exception) {
                    failure++;
                    lastError = truncate(exception.getMessage(), 1000);
                    log.warn(
                            "Inventory risk snapshot failed: storeId={}, productId={}",
                            item.getStoreId(), item.getProductId(), exception
                    );
                }
            }

            finishJob(
                    job,
                    total,
                    success,
                    failure,
                    "库存风险快照已生成：STOCKOUT=" + stockout
                            + "，LOW_STOCK=" + lowStock
                            + "，HIGH=" + highSeverity,
                    lastError
            );
            if (stockout + lowStock > 0) {
                businessEventPublisher.publishInventoryRiskDetected(
                        date,
                        stockout,
                        lowStock,
                        highSeverity
                );
            }
            return toResponse(job);
        } catch (Exception exception) {
            failJob(job, total, success, failure, exception);
            return toResponse(job);
        }
    }

    public synchronized ScheduledJobResponse runForecastEvaluation(
            LocalDate businessDate,
            String triggerType
    ) {
        LocalDate date = businessDate == null ? LocalDate.now() : businessDate;
        ScheduledJobLog job = startJob(JOB_FORECAST_EVALUATION, date, triggerType);
        if (isReusableSuccess(job)) {
            return toResponse(job);
        }

        int total = 0;
        int success = 0;
        int failure = 0;
        String lastError = null;
        try {
            List<Long> forecastIds = demandForecastMapper.selectDueUnevaluatedIds(date, 20_000);
            total = forecastIds.size();
            for (Long forecastId : forecastIds) {
                try {
                    demandForecastService.evaluate(forecastId);
                    success++;
                } catch (Exception exception) {
                    failure++;
                    lastError = truncate(exception.getMessage(), 1000);
                    log.warn("Forecast evaluation failed: forecastId={}", forecastId, exception);
                }
            }
            finishJob(
                    job,
                    total,
                    success,
                    failure,
                    "已回填到期预测的实际销量并计算误差",
                    lastError
            );
            return toResponse(job);
        } catch (Exception exception) {
            failJob(job, total, success, failure, exception);
            return toResponse(job);
        }
    }

    public PageResponse<ScheduledJobResponse> queryLogs(ScheduledJobQuery query) {
        validateDateRange(query);
        Page<ScheduledJobResponse> page = new Page<>(query.getPage(), query.getSize());
        IPage<ScheduledJobResponse> result = scheduledJobLogMapper.selectJobPage(
                page,
                normalizeJobName(query.getJobName()),
                normalizeStatus(query.getStatus()),
                query.getStartDate(),
                query.getEndDate()
        );
        return PageResponse.of(
                result.getRecords(),
                result.getCurrent(),
                result.getSize(),
                result.getTotal()
        );
    }

    private ScheduledJobLog startJob(
            String jobName,
            LocalDate businessDate,
            String triggerType
    ) {
        ScheduledJobLog existing = scheduledJobLogMapper.selectByNaturalKey(jobName, businessDate);
        if (existing != null) {
            if (ScheduledJobStatus.RUNNING.name().equals(existing.getStatus())) {
                throw new BusinessException(ResultCode.BUSINESS_ERROR, "该日期的任务正在执行中");
            }
            if (ScheduledJobStatus.SUCCESS.name().equals(existing.getStatus())) {
                return existing;
            }
            existing.setTriggerType(normalizeTriggerType(triggerType));
            existing.setStatus(ScheduledJobStatus.RUNNING.name());
            existing.setTotalCount(0);
            existing.setSuccessCount(0);
            existing.setFailureCount(0);
            existing.setResultSummary(null);
            existing.setErrorMessage(null);
            existing.setStartedAt(LocalDateTime.now());
            existing.setFinishedAt(null);
            existing.setUpdatedAt(LocalDateTime.now());
            scheduledJobLogMapper.updateById(existing);
            return existing;
        }

        LocalDateTime now = LocalDateTime.now();
        ScheduledJobLog job = new ScheduledJobLog();
        job.setJobName(jobName);
        job.setBusinessDate(businessDate);
        job.setTriggerType(normalizeTriggerType(triggerType));
        job.setStatus(ScheduledJobStatus.RUNNING.name());
        job.setTotalCount(0);
        job.setSuccessCount(0);
        job.setFailureCount(0);
        job.setStartedAt(now);
        job.setCreatedAt(now);
        job.setUpdatedAt(now);
        scheduledJobLogMapper.insert(job);
        return job;
    }

    private boolean isReusableSuccess(ScheduledJobLog job) {
        return ScheduledJobStatus.SUCCESS.name().equals(job.getStatus());
    }

    private void finishJob(
            ScheduledJobLog job,
            int total,
            int success,
            int failure,
            String summary,
            String lastError
    ) {
        job.setTotalCount(total);
        job.setSuccessCount(success);
        job.setFailureCount(failure);
        job.setStatus(outcomeRules.resolve(total, success, failure).name());
        job.setResultSummary(summary);
        job.setErrorMessage(lastError);
        job.setFinishedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        scheduledJobLogMapper.updateById(job);
    }

    private void failJob(
            ScheduledJobLog job,
            int total,
            int success,
            int failure,
            Exception exception
    ) {
        job.setTotalCount(total);
        job.setSuccessCount(success);
        job.setFailureCount(Math.max(failure, 1));
        job.setStatus(ScheduledJobStatus.FAILED.name());
        job.setResultSummary("任务执行失败");
        job.setErrorMessage(truncate(exception.getMessage(), 1000));
        job.setFinishedAt(LocalDateTime.now());
        job.setUpdatedAt(LocalDateTime.now());
        scheduledJobLogMapper.updateById(job);
        log.error("Scheduled job failed: jobName={}, businessDate={}",
                job.getJobName(), job.getBusinessDate(), exception);
    }

    private ScheduledJobResponse toResponse(ScheduledJobLog job) {
        ScheduledJobResponse response = new ScheduledJobResponse();
        response.setId(job.getId());
        response.setJobName(job.getJobName());
        response.setBusinessDate(job.getBusinessDate());
        response.setTriggerType(job.getTriggerType());
        response.setStatus(job.getStatus());
        response.setTotalCount(job.getTotalCount());
        response.setSuccessCount(job.getSuccessCount());
        response.setFailureCount(job.getFailureCount());
        response.setResultSummary(job.getResultSummary());
        response.setErrorMessage(job.getErrorMessage());
        response.setStartedAt(job.getStartedAt());
        response.setFinishedAt(job.getFinishedAt());
        response.setCreatedAt(job.getCreatedAt());
        response.setUpdatedAt(job.getUpdatedAt());
        return response;
    }

    private String normalizeTriggerType(String value) {
        return "SCHEDULED".equalsIgnoreCase(value) ? "SCHEDULED" : "MANUAL";
    }

    private String normalizeJobName(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        String normalized = value.trim().toUpperCase(Locale.ROOT);
        if (!List.of(
                JOB_DEMAND_FORECAST,
                JOB_INVENTORY_RISK,
                JOB_FORECAST_EVALUATION
        ).contains(normalized)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的任务名称");
        }
        return normalized;
    }

    private String normalizeStatus(String value) {
        if (!StringUtils.hasText(value)) {
            return null;
        }
        try {
            return ScheduledJobStatus.valueOf(
                    value.trim().toUpperCase(Locale.ROOT)
            ).name();
        } catch (IllegalArgumentException exception) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "不支持的任务状态");
        }
    }

    private void validateDateRange(ScheduledJobQuery query) {
        if (query.getStartDate() != null
                && query.getEndDate() != null
                && query.getStartDate().isAfter(query.getEndDate())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "开始日期不能晚于结束日期");
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) {
            return "未知错误";
        }
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }
}
