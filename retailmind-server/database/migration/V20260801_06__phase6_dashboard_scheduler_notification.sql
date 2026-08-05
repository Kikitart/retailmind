-- RetailMind 阶段六：经营驾驶舱、定时任务、RabbitMQ 与消息通知
-- 适用数据库：MySQL 8.4
-- 前置条件：阶段一至阶段五 migration 已执行。
-- 本脚本只新增阶段六表，不清空、不覆盖现有业务数据。

USE retailmind;

-- 一、执行前检查。
SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN (
      'business_event_outbox',
      'business_event_failure_log',
      'notification',
      'scheduled_job_log',
      'inventory_risk_snapshot'
  );

-- 二、事务型业务事件 Outbox。
-- 业务事务先落库，事务提交后发布 RabbitMQ；RabbitMQ 暂时不可用时由定时重试补发。
CREATE TABLE IF NOT EXISTS business_event_outbox (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    event_id VARCHAR(64) NOT NULL COMMENT '全局事件ID',
    event_type VARCHAR(64) NOT NULL COMMENT 'plan.submitted等事件类型',
    aggregate_type VARCHAR(64) NOT NULL COMMENT '业务对象类型',
    aggregate_id BIGINT NULL COMMENT '业务对象ID',
    routing_key VARCHAR(100) NOT NULL COMMENT 'RabbitMQ routing key',
    payload_json JSON NOT NULL COMMENT '完整业务事件载荷',
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING'
        COMMENT 'PENDING/PUBLISHED/FAILED',
    retry_count INT NOT NULL DEFAULT 0 COMMENT '发布重试次数',
    next_retry_at DATETIME(3) NULL COMMENT '下次重试时间',
    error_message VARCHAR(1000) NULL COMMENT '最近一次发布失败原因',
    published_at DATETIME(3) NULL COMMENT '发布成功时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_business_event_event_id (event_id),
    KEY idx_business_event_retry (status, next_retry_at, id),
    KEY idx_business_event_aggregate (aggregate_type, aggregate_id),
    KEY idx_business_event_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='可靠业务事件Outbox';

-- 三、业务事件最终消费失败日志。
-- 同一事件在同一队列只记录一次，消息正文仍会进入 RabbitMQ 死信队列。
CREATE TABLE IF NOT EXISTS business_event_failure_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    event_id VARCHAR(64) NOT NULL COMMENT '业务事件ID',
    event_type VARCHAR(64) NOT NULL COMMENT '事件类型',
    queue_name VARCHAR(120) NOT NULL COMMENT '消费队列',
    retry_count INT NOT NULL DEFAULT 0 COMMENT '最终重试次数',
    error_message VARCHAR(1000) NOT NULL COMMENT '最终失败原因',
    payload_json JSON NULL COMMENT '失败事件载荷',
    failed_at DATETIME(3) NOT NULL COMMENT '最终失败时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_event_failure_queue (event_id, queue_name),
    KEY idx_event_failure_type_time (event_type, failed_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='RabbitMQ业务事件最终消费失败日志';

-- 四、站内消息中心。
-- user_id + event_id 唯一，保证 RabbitMQ 重复投递不会生成重复消息。
CREATE TABLE IF NOT EXISTS notification (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    user_id BIGINT NOT NULL COMMENT '接收用户ID',
    event_id VARCHAR(64) NOT NULL COMMENT '来源业务事件ID',
    event_type VARCHAR(64) NOT NULL COMMENT '业务事件类型',
    title VARCHAR(200) NOT NULL COMMENT '消息标题',
    content VARCHAR(1000) NOT NULL COMMENT '消息正文',
    level VARCHAR(16) NOT NULL DEFAULT 'INFO'
        COMMENT 'INFO/WARNING/SUCCESS/ERROR',
    business_type VARCHAR(64) NULL COMMENT '关联业务类型',
    business_id BIGINT NULL COMMENT '关联业务ID',
    payload_json JSON NULL COMMENT '事件原始载荷',
    read_flag TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否已读',
    read_at DATETIME(3) NULL COMMENT '阅读时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_notification_user_event (user_id, event_id),
    KEY idx_notification_user_unread (user_id, read_flag, created_at),
    KEY idx_notification_event_type (event_type, created_at),
    KEY idx_notification_business (business_type, business_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='用户站内消息';

-- 五、每日定时任务执行日志。
-- job_name + business_date 唯一，防止同一天重复生成同一批任务结果。
CREATE TABLE IF NOT EXISTS scheduled_job_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    job_name VARCHAR(64) NOT NULL COMMENT '任务名称',
    business_date DATE NOT NULL COMMENT '业务日期',
    trigger_type VARCHAR(16) NOT NULL COMMENT 'SCHEDULED或MANUAL',
    status VARCHAR(24) NOT NULL COMMENT 'RUNNING/SUCCESS/PARTIAL_SUCCESS/FAILED',
    total_count INT NOT NULL DEFAULT 0 COMMENT '待处理总数',
    success_count INT NOT NULL DEFAULT 0 COMMENT '成功数',
    failure_count INT NOT NULL DEFAULT 0 COMMENT '失败数',
    result_summary VARCHAR(1000) NULL COMMENT '执行结果摘要',
    error_message VARCHAR(1000) NULL COMMENT '最近失败原因',
    started_at DATETIME(3) NOT NULL COMMENT '开始时间',
    finished_at DATETIME(3) NULL COMMENT '结束时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_scheduled_job_date (job_name, business_date),
    KEY idx_scheduled_job_status (status, business_date),
    KEY idx_scheduled_job_started_at (started_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='定时任务执行日志';

-- 六、每日库存风险快照。
-- 用于经营驾驶舱门店排行、最近30天风险趋势与风险预警，不回填伪造历史。
CREATE TABLE IF NOT EXISTS inventory_risk_snapshot (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    snapshot_date DATE NOT NULL COMMENT '快照日期',
    store_id BIGINT NOT NULL COMMENT '门店ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    risk_type VARCHAR(32) NOT NULL
        COMMENT 'STOCKOUT/LOW_STOCK/NORMAL/OVERSTOCK/NO_SALES',
    severity VARCHAR(16) NOT NULL COMMENT 'HIGH/MEDIUM/LOW',
    available_quantity INT NOT NULL DEFAULT 0 COMMENT '可用库存快照',
    forecast_demand INT NOT NULL DEFAULT 0 COMMENT '预测需求快照',
    expected_stock_at_horizon INT NOT NULL DEFAULT 0 COMMENT '预测期末库存',
    suggested_quantity INT NOT NULL DEFAULT 0 COMMENT '建议补货量',
    risk_reason VARCHAR(1000) NOT NULL COMMENT '风险解释',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_risk_snapshot_natural (snapshot_date, store_id, product_id),
    KEY idx_risk_snapshot_date_type (snapshot_date, risk_type),
    KEY idx_risk_snapshot_store_date (store_id, snapshot_date),
    KEY idx_risk_snapshot_product_date (product_id, snapshot_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='每日库存风险快照';

-- 七、执行后验收。
SHOW CREATE TABLE business_event_outbox;
SHOW CREATE TABLE business_event_failure_log;
SHOW CREATE TABLE notification;
SHOW CREATE TABLE scheduled_job_log;
SHOW CREATE TABLE inventory_risk_snapshot;

SELECT
    (SELECT COUNT(*) FROM business_event_outbox) AS business_event_count,
    (SELECT COUNT(*) FROM business_event_failure_log) AS event_failure_count,
    (SELECT COUNT(*) FROM notification) AS notification_count,
    (SELECT COUNT(*) FROM scheduled_job_log) AS scheduled_job_log_count,
    (SELECT COUNT(*) FROM inventory_risk_snapshot) AS risk_snapshot_count;
