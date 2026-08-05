-- RetailMind 阶段三：门店调拨与供应协同中心
-- 适用数据库：MySQL 8.4
-- 前置条件：阶段一、阶段二 migration 已执行。
-- 本脚本只新增阶段三字段和数据表，不清空或删除现有业务数据。

USE retailmind;

-- 一、扩展阶段二决策方案汇总字段。
ALTER TABLE decision_scheme
    ADD COLUMN converted_transfer_order_count INT NOT NULL DEFAULT 0
        COMMENT '转换生成的调拨草稿数量'
        AFTER converted_plan_id;

ALTER TABLE decision_scheme_item
    ADD COLUMN transfer_quantity INT NOT NULL DEFAULT 0
        COMMENT '门店调拨数量'
        AFTER allocated_quantity,
    ADD COLUMN purchase_quantity INT NOT NULL DEFAULT 0
        COMMENT '供应商采购数量'
        AFTER transfer_quantity,
    ADD COLUMN source_store_count INT NOT NULL DEFAULT 0
        COMMENT '参与调拨的来源门店数'
        AFTER purchase_quantity;

-- 兼容阶段二已有方案：原 allocated_quantity 全部视为采购数量。
UPDATE decision_scheme_item
SET purchase_quantity = allocated_quantity,
    transfer_quantity = 0,
    source_store_count = 0
WHERE purchase_quantity = 0
  AND transfer_quantity = 0
  AND allocated_quantity > 0;

ALTER TABLE decision_scheme
    MODIFY COLUMN fulfillment_mode VARCHAR(40) NOT NULL DEFAULT 'PURCHASE_ONLY'
        COMMENT 'PURCHASE_ONLY或TRANSFER_FIRST_PURCHASE_FALLBACK';

ALTER TABLE decision_scheme_item
    MODIFY COLUMN fulfillment_type VARCHAR(24) NOT NULL DEFAULT 'PURCHASE'
        COMMENT 'PURCHASE、TRANSFER或MIXED';

-- 二、决策方案中的跨店调拨分配快照。
CREATE TABLE IF NOT EXISTS decision_transfer_allocation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    scheme_id BIGINT NOT NULL COMMENT '决策方案ID',
    decision_item_id BIGINT NOT NULL COMMENT '决策方案商品明细ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    source_store_id BIGINT NOT NULL COMMENT '调出门店ID',
    target_store_id BIGINT NOT NULL COMMENT '调入门店ID',
    allocated_quantity INT NOT NULL COMMENT '分配调拨数量',
    pack_size INT NOT NULL DEFAULT 1 COMMENT '整箱数量',
    source_risk_type VARCHAR(32) NOT NULL COMMENT '调出门店风险类型快照',
    source_current_quantity_snapshot INT NOT NULL DEFAULT 0 COMMENT '调出门店现货快照',
    source_reserved_quantity_snapshot INT NOT NULL DEFAULT 0 COMMENT '调出门店预留库存快照',
    source_protected_quantity INT NOT NULL DEFAULT 0 COMMENT '调出门店保护库存量',
    source_transferable_quantity INT NOT NULL DEFAULT 0 COMMENT '调出门店安全可调拨数量',
    same_city TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否同城',
    allocation_reason VARCHAR(1000) NOT NULL COMMENT '调拨分配说明',
    calc_snapshot JSON NOT NULL COMMENT '调拨计算快照',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_decision_transfer_source (
        decision_item_id, source_store_id
    ),
    KEY idx_decision_transfer_scheme (scheme_id),
    KEY idx_decision_transfer_product (product_id),
    KEY idx_decision_transfer_source_store (source_store_id),
    KEY idx_decision_transfer_target_store (target_store_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='决策方案跨店调拨分配快照';

-- 三、门店调拨单主表。
CREATE TABLE IF NOT EXISTS transfer_order (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    transfer_no VARCHAR(64) NOT NULL COMMENT '调拨单号',
    source_store_id BIGINT NOT NULL COMMENT '调出门店ID',
    target_store_id BIGINT NOT NULL COMMENT '调入门店ID',
    decision_scheme_id BIGINT NULL COMMENT '来源决策方案ID',
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT'
        COMMENT 'DRAFT/PENDING/APPROVED/REJECTED/IN_TRANSIT/COMPLETED/CANCELLED',
    total_items INT NOT NULL DEFAULT 0 COMMENT '商品种类数',
    total_quantity INT NOT NULL DEFAULT 0 COMMENT '调拨总数量',
    created_by BIGINT NOT NULL COMMENT '创建人ID',
    approved_by BIGINT NULL COMMENT '审批人ID',
    approval_comment VARCHAR(500) NULL COMMENT '审批意见',
    remark VARCHAR(500) NULL COMMENT '备注',
    request_snapshot JSON NULL COMMENT '创建请求快照',
    submitted_at DATETIME(3) NULL COMMENT '提交时间',
    approved_at DATETIME(3) NULL COMMENT '审批时间',
    shipped_at DATETIME(3) NULL COMMENT '发货时间',
    received_at DATETIME(3) NULL COMMENT '收货时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_transfer_order_no (transfer_no),
    KEY idx_transfer_order_source_status (source_store_id, status),
    KEY idx_transfer_order_target_status (target_store_id, status),
    KEY idx_transfer_order_creator (created_by, created_at),
    KEY idx_transfer_order_scheme (decision_scheme_id),
    KEY idx_transfer_order_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='门店间库存调拨单';

-- 四、门店调拨单商品明细。
CREATE TABLE IF NOT EXISTS transfer_order_item (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    transfer_order_id BIGINT NOT NULL COMMENT '调拨单ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    requested_quantity INT NOT NULL COMMENT '申请调拨数量',
    approved_quantity INT NULL COMMENT '审批数量',
    shipped_quantity INT NULL COMMENT '实际发货数量',
    received_quantity INT NULL COMMENT '实际收货数量',
    pack_size INT NOT NULL DEFAULT 1 COMMENT '整箱数量',
    source_current_quantity_snapshot INT NOT NULL DEFAULT 0 COMMENT '调出门店现货快照',
    source_reserved_quantity_snapshot INT NOT NULL DEFAULT 0 COMMENT '调出门店预留库存快照',
    source_protected_quantity INT NOT NULL DEFAULT 0 COMMENT '调出门店保护库存',
    source_transferable_quantity INT NOT NULL DEFAULT 0 COMMENT '安全可调拨数量',
    target_shortage_quantity INT NOT NULL DEFAULT 0 COMMENT '调入门店需求缺口',
    allocation_reason VARCHAR(1000) NOT NULL COMMENT '调拨依据',
    calc_snapshot JSON NOT NULL COMMENT '调拨计算快照',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_transfer_order_item_product (transfer_order_id, product_id),
    KEY idx_transfer_item_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='门店调拨单商品明细';

-- 五、调拨状态流转操作日志。
CREATE TABLE IF NOT EXISTS transfer_action_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    transfer_order_id BIGINT NOT NULL COMMENT '调拨单ID',
    action_type VARCHAR(24) NOT NULL
        COMMENT 'CREATE/SUBMIT/APPROVE/REJECT/SHIP/RECEIVE/CANCEL',
    from_status VARCHAR(24) NULL COMMENT '原状态',
    to_status VARCHAR(24) NOT NULL COMMENT '新状态',
    operator_id BIGINT NOT NULL COMMENT '操作人ID',
    comment VARCHAR(500) NULL COMMENT '操作说明',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_transfer_action_order (transfer_order_id, id),
    KEY idx_transfer_action_operator (operator_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='调拨单状态流转操作日志';

-- 六、执行后验收。
SHOW CREATE TABLE decision_transfer_allocation;
SHOW CREATE TABLE transfer_order;
SHOW CREATE TABLE transfer_order_item;
SHOW CREATE TABLE transfer_action_log;

SELECT
    (SELECT COUNT(*) FROM decision_transfer_allocation) AS decision_transfer_allocation_count,
    (SELECT COUNT(*) FROM transfer_order) AS transfer_order_count,
    (SELECT COUNT(*) FROM transfer_order_item) AS transfer_order_item_count,
    (SELECT COUNT(*) FROM transfer_action_log) AS transfer_action_log_count;
