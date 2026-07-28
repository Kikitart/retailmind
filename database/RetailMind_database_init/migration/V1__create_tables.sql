USE retailmind;
SET NAMES utf8mb4;
SET FOREIGN_KEY_CHECKS = 0;

DROP TABLE IF EXISTS agent_step_log;
DROP TABLE IF EXISTS agent_task;
DROP TABLE IF EXISTS agent_message;
DROP TABLE IF EXISTS agent_conversation;
DROP TABLE IF EXISTS approval_record;
DROP TABLE IF EXISTS replenishment_item;
DROP TABLE IF EXISTS replenishment_plan;
DROP TABLE IF EXISTS sales_daily;
DROP TABLE IF EXISTS inventory;
DROP TABLE IF EXISTS supplier_product;
DROP TABLE IF EXISTS supplier;
DROP TABLE IF EXISTS product;
DROP TABLE IF EXISTS product_category;
DROP TABLE IF EXISTS store;
DROP TABLE IF EXISTS sys_user;
DROP TABLE IF EXISTS sys_role;

CREATE TABLE sys_role (
    id              BIGINT PRIMARY KEY,
    role_code       VARCHAR(32) NOT NULL UNIQUE COMMENT '角色编码',
    role_name       VARCHAR(64) NOT NULL COMMENT '角色名称',
    description     VARCHAR(255) NULL COMMENT '角色说明',
    enabled         TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                    ON UPDATE CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统角色';

CREATE TABLE sys_user (
    id              BIGINT PRIMARY KEY,
    username        VARCHAR(64) NOT NULL UNIQUE COMMENT '登录账号',
    password_hash   VARCHAR(100) NOT NULL COMMENT 'BCrypt密码哈希',
    real_name       VARCHAR(64) NOT NULL COMMENT '真实姓名',
    role_id         BIGINT NOT NULL COMMENT '角色ID',
    enabled         TINYINT(1) NOT NULL DEFAULT 1 COMMENT '是否启用',
    last_login_at   DATETIME(3) NULL,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                    ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_user_role FOREIGN KEY (role_id) REFERENCES sys_role(id),
    INDEX idx_user_role (role_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='系统用户';

CREATE TABLE store (
    id              BIGINT PRIMARY KEY,
    store_code      VARCHAR(32) NOT NULL UNIQUE COMMENT '门店编码',
    store_name      VARCHAR(100) NOT NULL UNIQUE COMMENT '门店名称',
    city            VARCHAR(50) NOT NULL COMMENT '城市',
    address         VARCHAR(255) NULL COMMENT '门店地址',
    enabled         TINYINT(1) NOT NULL DEFAULT 1,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                    ON UPDATE CURRENT_TIMESTAMP(3),
    INDEX idx_store_city (city)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门店';

CREATE TABLE product_category (
    id              BIGINT PRIMARY KEY,
    category_code   VARCHAR(32) NOT NULL UNIQUE,
    category_name   VARCHAR(64) NOT NULL UNIQUE,
    sort_order      INT NOT NULL DEFAULT 0,
    enabled         TINYINT(1) NOT NULL DEFAULT 1,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                    ON UPDATE CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品分类';

CREATE TABLE product (
    id              BIGINT PRIMARY KEY,
    product_code    VARCHAR(32) NOT NULL UNIQUE,
    product_name    VARCHAR(120) NOT NULL,
    category_id     BIGINT NOT NULL,
    unit            VARCHAR(16) NOT NULL,
    cost_price      DECIMAL(12,2) NOT NULL,
    sale_price      DECIMAL(12,2) NOT NULL,
    launch_date     DATE NOT NULL,
    enabled         TINYINT(1) NOT NULL DEFAULT 1,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                    ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_product_category FOREIGN KEY (category_id) REFERENCES product_category(id),
    CONSTRAINT ck_product_cost CHECK (cost_price >= 0),
    CONSTRAINT ck_product_sale CHECK (sale_price >= 0),
    INDEX idx_product_category (category_id),
    INDEX idx_product_name (product_name)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品';

CREATE TABLE supplier (
    id              BIGINT PRIMARY KEY,
    supplier_code   VARCHAR(32) NOT NULL UNIQUE,
    supplier_name   VARCHAR(120) NOT NULL UNIQUE,
    contact_name    VARCHAR(64) NULL,
    contact_phone   VARCHAR(32) NULL,
    enabled         TINYINT(1) NOT NULL DEFAULT 1,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                    ON UPDATE CURRENT_TIMESTAMP(3)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='供应商';

CREATE TABLE supplier_product (
    id                  BIGINT PRIMARY KEY,
    supplier_id         BIGINT NOT NULL,
    product_id          BIGINT NOT NULL,
    lead_time_days      INT NOT NULL COMMENT '交货周期（天）',
    safety_stock_days   INT NOT NULL COMMENT '安全库存天数',
    pack_size           INT NOT NULL COMMENT '每箱数量',
    min_order_qty       INT NOT NULL COMMENT '最小起订量',
    purchase_price      DECIMAL(12,2) NOT NULL,
    enabled             TINYINT(1) NOT NULL DEFAULT 1,
    created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                        ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_sp_supplier FOREIGN KEY (supplier_id) REFERENCES supplier(id),
    CONSTRAINT fk_sp_product FOREIGN KEY (product_id) REFERENCES product(id),
    CONSTRAINT uk_sp_product UNIQUE (product_id),
    CONSTRAINT ck_sp_lead CHECK (lead_time_days BETWEEN 1 AND 30),
    CONSTRAINT ck_sp_safety CHECK (safety_stock_days BETWEEN 0 AND 30),
    CONSTRAINT ck_sp_pack CHECK (pack_size > 0),
    CONSTRAINT ck_sp_moq CHECK (min_order_qty > 0),
    CONSTRAINT ck_sp_price CHECK (purchase_price >= 0),
    INDEX idx_sp_supplier (supplier_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='商品供应规则';

CREATE TABLE inventory (
    id                      BIGINT AUTO_INCREMENT PRIMARY KEY,
    store_id                BIGINT NOT NULL,
    product_id              BIGINT NOT NULL,
    current_quantity        INT NOT NULL DEFAULT 0,
    in_transit_quantity     INT NOT NULL DEFAULT 0,
    reserved_quantity       INT NOT NULL DEFAULT 0,
    updated_at              DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_inventory_store FOREIGN KEY (store_id) REFERENCES store(id),
    CONSTRAINT fk_inventory_product FOREIGN KEY (product_id) REFERENCES product(id),
    CONSTRAINT uk_inventory_store_product UNIQUE (store_id, product_id),
    CONSTRAINT ck_inventory_current CHECK (current_quantity >= 0),
    CONSTRAINT ck_inventory_transit CHECK (in_transit_quantity >= 0),
    CONSTRAINT ck_inventory_reserved CHECK (reserved_quantity >= 0),
    INDEX idx_inventory_product (product_id),
    INDEX idx_inventory_store (store_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门店商品库存';

CREATE TABLE sales_daily (
    id              BIGINT AUTO_INCREMENT PRIMARY KEY,
    store_id        BIGINT NOT NULL,
    product_id      BIGINT NOT NULL,
    sale_date       DATE NOT NULL,
    sale_quantity   INT NOT NULL DEFAULT 0,
    sale_amount     DECIMAL(14,2) NOT NULL DEFAULT 0,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_sales_store FOREIGN KEY (store_id) REFERENCES store(id),
    CONSTRAINT fk_sales_product FOREIGN KEY (product_id) REFERENCES product(id),
    CONSTRAINT uk_sales_daily UNIQUE (store_id, product_id, sale_date),
    CONSTRAINT ck_sales_quantity CHECK (sale_quantity >= 0),
    CONSTRAINT ck_sales_amount CHECK (sale_amount >= 0),
    INDEX idx_sales_date_store (sale_date, store_id),
    INDEX idx_sales_product_date (product_id, sale_date),
    INDEX idx_sales_store_product_date (store_id, product_id, sale_date)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='门店商品每日销售汇总';

CREATE TABLE replenishment_plan (
    id                  BIGINT PRIMARY KEY,
    plan_no             VARCHAR(40) NOT NULL UNIQUE,
    store_id            BIGINT NOT NULL,
    created_by          BIGINT NOT NULL,
    source_type         ENUM('MANUAL','AGENT') NOT NULL DEFAULT 'MANUAL',
    source_task_id      BIGINT NULL COMMENT '来源Agent任务ID，不建立外键以避免业务耦合',
    status              ENUM('DRAFT','PENDING','APPROVED','REJECTED','CANCELLED')
                        NOT NULL DEFAULT 'DRAFT',
    total_items         INT NOT NULL DEFAULT 0,
    total_quantity      INT NOT NULL DEFAULT 0,
    estimated_amount    DECIMAL(14,2) NOT NULL DEFAULT 0,
    remark              VARCHAR(500) NULL,
    submitted_at        DATETIME(3) NULL,
    completed_at        DATETIME(3) NULL,
    created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                        ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_plan_store FOREIGN KEY (store_id) REFERENCES store(id),
    CONSTRAINT fk_plan_creator FOREIGN KEY (created_by) REFERENCES sys_user(id),
    CONSTRAINT ck_plan_totals CHECK (
        total_items >= 0 AND total_quantity >= 0 AND estimated_amount >= 0
    ),
    INDEX idx_plan_store_status (store_id, status),
    INDEX idx_plan_creator (created_by),
    INDEX idx_plan_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='补货计划';

CREATE TABLE replenishment_item (
    id                      BIGINT PRIMARY KEY,
    plan_id                 BIGINT NOT NULL,
    product_id              BIGINT NOT NULL,
    supplier_id             BIGINT NOT NULL,
    suggested_quantity      INT NOT NULL,
    requested_quantity      INT NOT NULL,
    approved_quantity       INT NULL,
    unit_purchase_price     DECIMAL(12,2) NOT NULL,
    reason                  VARCHAR(500) NULL,
    calc_snapshot           JSON NULL COMMENT '创建计划时的补货计算快照',
    created_at              DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at              DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                            ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_item_plan FOREIGN KEY (plan_id) REFERENCES replenishment_plan(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_item_product FOREIGN KEY (product_id) REFERENCES product(id),
    CONSTRAINT fk_item_supplier FOREIGN KEY (supplier_id) REFERENCES supplier(id),
    CONSTRAINT uk_item_plan_product UNIQUE (plan_id, product_id),
    CONSTRAINT ck_item_suggested CHECK (suggested_quantity > 0),
    CONSTRAINT ck_item_requested CHECK (requested_quantity > 0),
    CONSTRAINT ck_item_approved CHECK (approved_quantity IS NULL OR approved_quantity >= 0),
    CONSTRAINT ck_item_price CHECK (unit_purchase_price >= 0),
    INDEX idx_item_product (product_id),
    INDEX idx_item_supplier (supplier_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='补货明细';

CREATE TABLE approval_record (
    id              BIGINT PRIMARY KEY,
    plan_id         BIGINT NOT NULL,
    operator_id     BIGINT NOT NULL,
    action_type     ENUM('SUBMIT','APPROVE','REJECT','CANCEL') NOT NULL,
    opinion         VARCHAR(500) NULL,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_approval_plan FOREIGN KEY (plan_id) REFERENCES replenishment_plan(id)
        ON DELETE CASCADE,
    CONSTRAINT fk_approval_operator FOREIGN KEY (operator_id) REFERENCES sys_user(id),
    INDEX idx_approval_plan_time (plan_id, created_at),
    INDEX idx_approval_operator (operator_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='补货审批记录';

CREATE TABLE agent_conversation (
    id                  BIGINT PRIMARY KEY,
    user_id             BIGINT NOT NULL,
    title               VARCHAR(200) NOT NULL,
    status              ENUM('ACTIVE','ARCHIVED') NOT NULL DEFAULT 'ACTIVE',
    conversation_summary TEXT NULL,
    last_message_at     DATETIME(3) NULL,
    created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                        ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_conversation_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    INDEX idx_conversation_user_time (user_id, last_message_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Agent会话';

CREATE TABLE agent_message (
    id                  BIGINT PRIMARY KEY,
    conversation_id     BIGINT NOT NULL,
    message_role        ENUM('USER','ASSISTANT','TOOL','SYSTEM') NOT NULL,
    content             LONGTEXT NOT NULL,
    structured_content  JSON NULL,
    tool_name           VARCHAR(100) NULL,
    created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_message_conversation FOREIGN KEY (conversation_id)
        REFERENCES agent_conversation(id) ON DELETE CASCADE,
    INDEX idx_message_conversation_time (conversation_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Agent消息';

CREATE TABLE agent_task (
    id                  BIGINT PRIMARY KEY,
    task_no             VARCHAR(50) NOT NULL UNIQUE,
    conversation_id     BIGINT NOT NULL,
    user_id             BIGINT NOT NULL,
    query_text          TEXT NOT NULL,
    intent_code         VARCHAR(64) NULL,
    task_status         ENUM(
                            'PENDING','RUNNING','WAITING_CONFIRMATION',
                            'SUCCESS','FAILED','CANCELLED'
                        ) NOT NULL DEFAULT 'PENDING',
    current_node        VARCHAR(100) NULL,
    result_json         JSON NULL,
    error_code          VARCHAR(64) NULL,
    error_message       VARCHAR(1000) NULL,
    started_at          DATETIME(3) NULL,
    finished_at         DATETIME(3) NULL,
    created_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at          DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
                        ON UPDATE CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_task_conversation FOREIGN KEY (conversation_id)
        REFERENCES agent_conversation(id) ON DELETE CASCADE,
    CONSTRAINT fk_task_user FOREIGN KEY (user_id) REFERENCES sys_user(id),
    INDEX idx_task_user_status (user_id, task_status),
    INDEX idx_task_conversation (conversation_id),
    INDEX idx_task_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Agent任务';

CREATE TABLE agent_step_log (
    id              BIGINT PRIMARY KEY,
    task_id         BIGINT NOT NULL,
    step_no         INT NOT NULL,
    node_name       VARCHAR(100) NOT NULL,
    event_type      VARCHAR(64) NOT NULL,
    step_status     ENUM('STARTED','SUCCESS','FAILED','SKIPPED') NOT NULL,
    input_summary   TEXT NULL,
    output_summary  TEXT NULL,
    duration_ms     BIGINT NULL,
    error_message   VARCHAR(1000) NULL,
    created_at      DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    CONSTRAINT fk_step_task FOREIGN KEY (task_id) REFERENCES agent_task(id)
        ON DELETE CASCADE,
    CONSTRAINT uk_step_task_no UNIQUE (task_id, step_no),
    CONSTRAINT ck_step_duration CHECK (duration_ms IS NULL OR duration_ms >= 0),
    INDEX idx_step_task_time (task_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci COMMENT='Agent节点执行日志';

SET FOREIGN_KEY_CHECKS = 1;
