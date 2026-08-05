-- RetailMind 阶段四：采购、发货与入库
-- 适用数据库：MySQL 8.4
-- 前置条件：阶段一、阶段二、阶段三 migration 已执行。
-- 本脚本只新增采购执行相关数据表，不清空、不删除现有业务数据。

USE retailmind;

-- 一、执行前检查。
SELECT id, plan_no, store_id, status, total_items, total_quantity, estimated_amount
FROM replenishment_plan
WHERE status = 'APPROVED'
ORDER BY id DESC
LIMIT 20;

-- 二、采购单主表：同一补货计划、同一供应商只生成一张采购单。
CREATE TABLE IF NOT EXISTS purchase_order (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    purchase_no VARCHAR(64) NOT NULL COMMENT '采购单号',
    replenishment_plan_id BIGINT NOT NULL COMMENT '来源补货计划ID',
    store_id BIGINT NOT NULL COMMENT '收货门店ID',
    supplier_id BIGINT NOT NULL COMMENT '供应商ID',
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED'
        COMMENT 'CREATED/CONFIRMED/SHIPPED/PARTIALLY_RECEIVED/RECEIVED/CANCELLED',
    total_items INT NOT NULL DEFAULT 0 COMMENT '商品种类数',
    total_quantity INT NOT NULL DEFAULT 0 COMMENT '采购总数量',
    received_quantity INT NOT NULL DEFAULT 0 COMMENT '累计已入库数量',
    total_amount DECIMAL(14, 2) NOT NULL DEFAULT 0.00 COMMENT '采购总金额',
    created_by BIGINT NOT NULL COMMENT '采购单创建人ID',
    confirmed_by BIGINT NULL COMMENT '供应商确认操作人ID',
    supplier_confirmation_no VARCHAR(100) NULL COMMENT '供应商确认号',
    shipment_no VARCHAR(100) NULL COMMENT '供应商发货单号',
    expected_arrival_date DATE NULL COMMENT '预计到货日期',
    remark VARCHAR(500) NULL COMMENT '采购执行备注',
    confirmed_at DATETIME(3) NULL COMMENT '供应商确认时间',
    shipped_at DATETIME(3) NULL COMMENT '发货时间',
    received_at DATETIME(3) NULL COMMENT '全部入库完成时间',
    cancelled_by BIGINT NULL COMMENT '取消操作人ID',
    cancelled_at DATETIME(3) NULL COMMENT '取消时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_purchase_order_no (purchase_no),
    UNIQUE KEY uk_purchase_plan_supplier (replenishment_plan_id, supplier_id),
    UNIQUE KEY uk_purchase_supplier_confirmation (supplier_id, supplier_confirmation_no),
    UNIQUE KEY uk_purchase_supplier_shipment (supplier_id, shipment_no),
    KEY idx_purchase_store_status (store_id, status),
    KEY idx_purchase_supplier_status (supplier_id, status),
    KEY idx_purchase_plan (replenishment_plan_id),
    KEY idx_purchase_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='供应商采购执行单';

-- 三、采购单商品明细。
CREATE TABLE IF NOT EXISTS purchase_order_item (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    purchase_order_id BIGINT NOT NULL COMMENT '采购单ID',
    replenishment_item_id BIGINT NOT NULL COMMENT '来源补货明细ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    ordered_quantity INT NOT NULL COMMENT '采购数量',
    shipped_quantity INT NOT NULL DEFAULT 0 COMMENT '供应商已发货数量',
    received_quantity INT NOT NULL DEFAULT 0 COMMENT '累计已入库数量',
    unit_purchase_price DECIMAL(12, 2) NOT NULL COMMENT '采购单价快照',
    line_amount DECIMAL(14, 2) NOT NULL COMMENT '采购行金额',
    source_snapshot JSON NOT NULL COMMENT '补货审批与计算来源快照',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_purchase_item_product (purchase_order_id, product_id),
    UNIQUE KEY uk_purchase_replenishment_item (replenishment_item_id),
    KEY idx_purchase_item_order (purchase_order_id),
    KEY idx_purchase_item_product (product_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='采购单商品明细';

-- 四、到货入库记录。idempotency_key 全局唯一，保证重复请求不重复增加库存。
CREATE TABLE IF NOT EXISTS inbound_record (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    inbound_no VARCHAR(64) NOT NULL COMMENT '入库记录号',
    purchase_order_id BIGINT NOT NULL COMMENT '采购单ID',
    idempotency_key VARCHAR(100) NOT NULL COMMENT '入库请求幂等号',
    total_received_quantity INT NOT NULL COMMENT '本次入库总数量',
    received_by BIGINT NOT NULL COMMENT '入库操作人ID',
    remark VARCHAR(500) NULL COMMENT '入库备注',
    detail_json JSON NOT NULL COMMENT '本次各采购明细到货数量及库存变化快照',
    received_at DATETIME(3) NOT NULL COMMENT '入库时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_inbound_no (inbound_no),
    UNIQUE KEY uk_inbound_idempotency (idempotency_key),
    KEY idx_inbound_purchase_order (purchase_order_id, id),
    KEY idx_inbound_received_at (received_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='采购到货入库记录';

-- 五、执行后验收。
SHOW CREATE TABLE purchase_order;
SHOW CREATE TABLE purchase_order_item;
SHOW CREATE TABLE inbound_record;

SELECT
    (SELECT COUNT(*) FROM purchase_order) AS purchase_order_count,
    (SELECT COUNT(*) FROM purchase_order_item) AS purchase_order_item_count,
    (SELECT COUNT(*) FROM inbound_record) AS inbound_record_count;
