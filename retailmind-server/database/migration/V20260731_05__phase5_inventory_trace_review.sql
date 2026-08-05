-- RetailMind 阶段五：库存流水与效果复盘
-- 适用数据库：MySQL 8.4
-- 前置条件：阶段一至阶段四 migration 已执行。
-- 本脚本只新增库存流水和补货效果复盘表，不清空、不删除现有业务数据。

USE retailmind;

-- 一、执行前检查。
SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('inventory_transaction', 'replenishment_effect');

-- 二、库存流水。
-- 除当前库存外，同时保存预留与在途数量变化，确保采购发货、调拨发货和收货均可追溯。
CREATE TABLE IF NOT EXISTS inventory_transaction (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    transaction_no VARCHAR(64) NOT NULL COMMENT '库存流水号',
    store_id BIGINT NOT NULL COMMENT '门店ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    transaction_type VARCHAR(40) NOT NULL
        COMMENT 'PURCHASE_IN_TRANSIT/PURCHASE_INBOUND/TRANSFER_RESERVATION/TRANSFER_OUT/TRANSFER_IN_TRANSIT/TRANSFER_IN/SALE/MANUAL_ADJUSTMENT',
    before_quantity INT NOT NULL COMMENT '变更前当前库存',
    change_quantity INT NOT NULL DEFAULT 0 COMMENT '当前库存变化量，可为负数',
    after_quantity INT NOT NULL COMMENT '变更后当前库存',
    before_in_transit_quantity INT NOT NULL DEFAULT 0 COMMENT '变更前在途库存',
    in_transit_change_quantity INT NOT NULL DEFAULT 0 COMMENT '在途库存变化量',
    after_in_transit_quantity INT NOT NULL DEFAULT 0 COMMENT '变更后在途库存',
    before_reserved_quantity INT NOT NULL DEFAULT 0 COMMENT '变更前预留库存',
    reserved_change_quantity INT NOT NULL DEFAULT 0 COMMENT '预留库存变化量',
    after_reserved_quantity INT NOT NULL DEFAULT 0 COMMENT '变更后预留库存',
    business_type VARCHAR(40) NOT NULL COMMENT 'PURCHASE_ORDER/TRANSFER_ORDER/MANUAL_ADJUSTMENT等',
    business_id BIGINT NULL COMMENT '关联业务主键',
    operator_id BIGINT NULL COMMENT '操作人ID，系统任务可为空',
    idempotency_key VARCHAR(160) NOT NULL COMMENT '幂等键',
    remark VARCHAR(500) NULL COMMENT '流水说明',
    snapshot_json JSON NULL COMMENT '操作上下文快照',
    occurred_at DATETIME(3) NOT NULL COMMENT '实际发生时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_inventory_transaction_no (transaction_no),
    UNIQUE KEY uk_inventory_transaction_idempotency (idempotency_key),
    KEY idx_inventory_transaction_store_time (store_id, occurred_at),
    KEY idx_inventory_transaction_product_time (product_id, occurred_at),
    KEY idx_inventory_transaction_type_time (transaction_type, occurred_at),
    KEY idx_inventory_transaction_business (business_type, business_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='库存数量、在途与预留变化流水';

-- 三、补货效果复盘。
-- 每个补货明细只保留一条最新复盘结果，重复刷新执行更新而不是插入重复数据。
CREATE TABLE IF NOT EXISTS replenishment_effect (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    replenishment_plan_id BIGINT NOT NULL COMMENT '补货计划ID',
    replenishment_item_id BIGINT NOT NULL COMMENT '补货明细ID',
    decision_scheme_id BIGINT NULL COMMENT '来源决策方案ID',
    decision_scheme_item_id BIGINT NULL COMMENT '来源决策方案明细ID',
    store_id BIGINT NOT NULL COMMENT '门店ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    before_risk_type VARCHAR(32) NULL COMMENT '补货前风险类型',
    before_severity VARCHAR(16) NULL COMMENT '补货前严重程度',
    after_risk_type VARCHAR(32) NOT NULL COMMENT '当前复盘风险类型',
    after_severity VARCHAR(16) NOT NULL COMMENT '当前复盘严重程度',
    suggested_quantity INT NOT NULL DEFAULT 0 COMMENT '系统建议数量',
    requested_quantity INT NOT NULL DEFAULT 0 COMMENT '人工申请或方案采购数量',
    approved_quantity INT NOT NULL DEFAULT 0 COMMENT '审批数量',
    transfer_planned_quantity INT NOT NULL DEFAULT 0 COMMENT '方案计划调拨数量',
    purchase_received_quantity INT NOT NULL DEFAULT 0 COMMENT '采购实际到货数量',
    transfer_received_quantity INT NOT NULL DEFAULT 0 COMMENT '调拨实际收货数量',
    actual_received_quantity INT NOT NULL DEFAULT 0 COMMENT '采购与调拨实际到货合计',
    expected_execution_quantity INT NOT NULL DEFAULT 0 COMMENT '本次计划应执行总数量',
    quantity_deviation INT NOT NULL DEFAULT 0 COMMENT '实际到货与系统建议的数量差',
    request_deviation INT NOT NULL DEFAULT 0 COMMENT '申请数量与系统建议的数量差',
    approval_deviation INT NOT NULL DEFAULT 0 COMMENT '审批数量与系统建议的数量差',
    still_shortage TINYINT(1) NOT NULL DEFAULT 0 COMMENT '当前是否仍缺货或低库存',
    overstock TINYINT(1) NOT NULL DEFAULT 0 COMMENT '当前是否积压',
    review_status VARCHAR(24) NOT NULL COMMENT 'NOT_STARTED/IN_PROGRESS/COMPLETED',
    review_snapshot JSON NOT NULL COMMENT '复盘计算依据快照',
    evaluated_at DATETIME(3) NOT NULL COMMENT '复盘时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_replenishment_effect_item (replenishment_item_id),
    KEY idx_replenishment_effect_plan (replenishment_plan_id),
    KEY idx_replenishment_effect_store_time (store_id, evaluated_at),
    KEY idx_replenishment_effect_product_time (product_id, evaluated_at),
    KEY idx_replenishment_effect_status (review_status, evaluated_at),
    KEY idx_replenishment_effect_scheme (decision_scheme_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='补货、采购和调拨执行效果复盘';

-- 四、说明。
-- 阶段五启用前已经发生的历史库存变更不自动反推流水，避免根据当前库存伪造变更前数量。
-- 阶段五启用后的采购、调拨和人工调整会在同一事务中自动写入库存流水。

-- 五、执行后验收。
SHOW CREATE TABLE inventory_transaction;
SHOW CREATE TABLE replenishment_effect;

SELECT
    (SELECT COUNT(*) FROM inventory_transaction) AS inventory_transaction_count,
    (SELECT COUNT(*) FROM replenishment_effect) AS replenishment_effect_count;
