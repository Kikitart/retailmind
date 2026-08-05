-- RetailMind 阶段二：智能决策工作台
-- 适用数据库：MySQL 8.4
-- 执行方式：在 retailmind 数据库中执行一次；脚本不会清空或修改现有业务数据。

USE retailmind;

-- 一、执行前检查：正常情况下下面两张表尚不存在。
SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('decision_scheme', 'decision_scheme_item');

-- 二、扩展原补货计划来源类型。
-- 兼容两种常见旧结构：ENUM，或带 CHECK 约束的 VARCHAR/CHAR。
-- 全程保留原 MANUAL、AGENT 数据，只新增 DECISION 合法值。
SET @source_type_data_type = (
    SELECT DATA_TYPE
    FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 'replenishment_plan'
      AND COLUMN_NAME = 'source_type'
    LIMIT 1
);

SET @source_type_check_name = (
    SELECT tc.CONSTRAINT_NAME
    FROM information_schema.TABLE_CONSTRAINTS tc
    INNER JOIN information_schema.CHECK_CONSTRAINTS cc
        ON cc.CONSTRAINT_SCHEMA = tc.CONSTRAINT_SCHEMA
       AND cc.CONSTRAINT_NAME = tc.CONSTRAINT_NAME
    WHERE tc.CONSTRAINT_SCHEMA = DATABASE()
      AND tc.TABLE_NAME = 'replenishment_plan'
      AND tc.CONSTRAINT_TYPE = 'CHECK'
      AND LOWER(cc.CHECK_CLAUSE) LIKE '%source_type%'
    LIMIT 1
);

SET @drop_source_type_check_sql = IF(
    @source_type_check_name IS NULL,
    'SELECT ''未发现source_type CHECK约束，无需删除'' AS migration_info',
    CONCAT(
        'ALTER TABLE replenishment_plan DROP CHECK `',
        REPLACE(@source_type_check_name, '`', '``'),
        '`'
    )
);
PREPARE drop_source_type_check_stmt FROM @drop_source_type_check_sql;
EXECUTE drop_source_type_check_stmt;
DEALLOCATE PREPARE drop_source_type_check_stmt;

SET @alter_source_type_sql = IF(
    @source_type_data_type = 'enum',
    'ALTER TABLE replenishment_plan MODIFY COLUMN source_type ENUM(''MANUAL'',''DECISION'',''AGENT'') NOT NULL COMMENT ''创建来源：人工、决策方案或Agent''',
    'SELECT ''replenishment_plan.source_type不是ENUM，无需修改字段类型'' AS migration_info'
);
PREPARE alter_source_type_stmt FROM @alter_source_type_sql;
EXECUTE alter_source_type_stmt;
DEALLOCATE PREPARE alter_source_type_stmt;

SET @restore_source_type_check_sql = IF(
    @source_type_check_name IS NOT NULL AND @source_type_data_type <> 'enum',
    CONCAT(
        'ALTER TABLE replenishment_plan ADD CONSTRAINT `',
        REPLACE(@source_type_check_name, '`', '``'),
        '` CHECK (source_type IN (''MANUAL'',''DECISION'',''AGENT''))'
    ),
    'SELECT ''source_type无需恢复CHECK约束'' AS migration_info'
);
PREPARE restore_source_type_check_stmt FROM @restore_source_type_check_sql;
EXECUTE restore_source_type_check_stmt;
DEALLOCATE PREPARE restore_source_type_check_stmt;

-- 三、批量智能决策方案主表。
CREATE TABLE IF NOT EXISTS decision_scheme (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    scheme_no VARCHAR(64) NOT NULL COMMENT '决策方案编号',
    store_id BIGINT NOT NULL COMMENT '目标门店ID',
    category_id BIGINT NULL COMMENT '商品分类ID，空表示全部分类',
    risk_type VARCHAR(32) NULL COMMENT 'STOCKOUT或LOW_STOCK，空表示两类均处理',
    only_high_risk TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否仅处理HIGH严重程度',
    forecast_horizon_days INT NOT NULL COMMENT '预测周期，7或14天',
    forecast_method VARCHAR(40) NOT NULL COMMENT '需求预测方法',
    budget_limit DECIMAL(14,2) NOT NULL COMMENT '预算上限',
    prefer_transfer TINYINT(1) NOT NULL DEFAULT 0 COMMENT '是否优先调拨，阶段二仅记录偏好',
    fulfillment_mode VARCHAR(32) NOT NULL DEFAULT 'PURCHASE_ONLY' COMMENT '阶段二固定为仅采购',
    status VARCHAR(24) NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT或CONVERTED',
    total_candidates INT NOT NULL DEFAULT 0 COMMENT '候选商品数量',
    selected_items INT NOT NULL DEFAULT 0 COMMENT '已获得预算的商品数量',
    unmet_items INT NOT NULL DEFAULT 0 COMMENT '仍有未满足数量的商品数',
    total_suggested_quantity INT NOT NULL DEFAULT 0 COMMENT '系统建议总数量',
    total_allocated_quantity INT NOT NULL DEFAULT 0 COMMENT '预算实际分配总数量',
    suggested_amount DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '完整建议总金额',
    allocated_amount DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '实际分配金额',
    remaining_budget DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '剩余预算',
    created_by BIGINT NOT NULL COMMENT '创建人ID',
    converted_plan_id BIGINT NULL COMMENT '转换后的补货计划ID',
    remark VARCHAR(500) NULL COMMENT '方案备注',
    decision_note VARCHAR(1000) NOT NULL COMMENT '阶段边界和决策说明',
    generation_snapshot JSON NULL COMMENT '方案生成条件、排序规则和汇总快照',
    converted_at DATETIME(3) NULL COMMENT '转换为补货草稿时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_decision_scheme_no (scheme_no),
    KEY idx_decision_scheme_store_status (store_id, status),
    KEY idx_decision_scheme_created_by (created_by, created_at),
    KEY idx_decision_scheme_converted_plan (converted_plan_id),
    KEY idx_decision_scheme_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='预算约束下的批量补货决策方案';

-- 四、决策方案商品明细表。
CREATE TABLE IF NOT EXISTS decision_scheme_item (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    scheme_id BIGINT NOT NULL COMMENT '决策方案ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    supplier_id BIGINT NOT NULL COMMENT '供应商ID',
    priority_rank INT NOT NULL COMMENT '预算分配优先级',
    risk_type VARCHAR(32) NOT NULL COMMENT 'STOCKOUT或LOW_STOCK',
    severity VARCHAR(16) NOT NULL COMMENT 'HIGH、MEDIUM或LOW',
    sellable_days DECIMAL(14,4) NULL COMMENT '可售天数',
    forecast_daily_average DECIMAL(14,4) NOT NULL DEFAULT 0 COMMENT '预测日均销量',
    forecast_demand INT NOT NULL DEFAULT 0 COMMENT '预测周期需求量',
    available_quantity INT NOT NULL DEFAULT 0 COMMENT '当前可用库存',
    suggested_quantity INT NOT NULL DEFAULT 0 COMMENT '完整建议数量',
    allocated_quantity INT NOT NULL DEFAULT 0 COMMENT '预算分配数量',
    unmet_quantity INT NOT NULL DEFAULT 0 COMMENT '未满足数量',
    pack_size INT NOT NULL DEFAULT 1 COMMENT '整箱数量',
    min_order_qty INT NOT NULL DEFAULT 1 COMMENT '最小起订量',
    unit_purchase_price DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '采购单价',
    suggested_amount DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '完整建议金额',
    allocated_amount DECIMAL(14,2) NOT NULL DEFAULT 0 COMMENT '预算分配金额',
    allocation_status VARCHAR(24) NOT NULL COMMENT 'FULL、PARTIAL或UNFUNDED',
    fulfillment_type VARCHAR(24) NOT NULL DEFAULT 'PURCHASE' COMMENT '阶段二固定为PURCHASE',
    risk_reason VARCHAR(1000) NOT NULL COMMENT '风险原因',
    priority_reason VARCHAR(1000) NOT NULL COMMENT '优先级说明',
    allocation_reason VARCHAR(1000) NOT NULL COMMENT '预算分配说明',
    calc_snapshot JSON NOT NULL COMMENT '风险、预测与预算计算快照',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_decision_scheme_item_product (scheme_id, product_id),
    KEY idx_decision_scheme_item_priority (scheme_id, priority_rank),
    KEY idx_decision_scheme_item_status (scheme_id, allocation_status),
    KEY idx_decision_scheme_item_product (product_id),
    KEY idx_decision_scheme_item_supplier (supplier_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='智能决策方案商品预算分配明细';

-- 五、执行后验收。
SHOW CREATE TABLE decision_scheme;
SHOW CREATE TABLE decision_scheme_item;

SELECT
    (SELECT COUNT(*) FROM decision_scheme) AS decision_scheme_count,
    (SELECT COUNT(*) FROM decision_scheme_item) AS decision_scheme_item_count;
