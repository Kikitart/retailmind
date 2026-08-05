-- RetailMind 阶段七：Agent 任务中心与受控业务工具网关（Java 侧）
-- 适用数据库：MySQL 8.4
-- 前置条件：阶段一至阶段六 migration 已执行。
-- 本脚本只新增 Agent 任务、步骤、工具审计和人工确认表，不清空、不覆盖现有业务数据。

USE retailmind;

-- 一、Agent 任务。
CREATE TABLE IF NOT EXISTS agent_task (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_no VARCHAR(64) NOT NULL COMMENT '任务编号',
    thread_id VARCHAR(64) NOT NULL COMMENT '后续 LangGraph 恢复使用的线程ID',
    user_id BIGINT NOT NULL COMMENT '发起用户ID',
    question VARCHAR(1000) NOT NULL COMMENT '用户问题',
    intent VARCHAR(64) NULL COMMENT '可选业务意图',
    context_json JSON NULL COMMENT '门店、商品、分类等结构化上下文',
    status VARCHAR(32) NOT NULL DEFAULT 'CREATED'
        COMMENT 'CREATED/RUNNING/WAITING_CONFIRMATION/SUCCEEDED/FAILED/CANCELLED',
    max_tool_calls INT NOT NULL DEFAULT 12 COMMENT '单任务最大工具调用次数',
    tool_call_count INT NOT NULL DEFAULT 0 COMMENT '已调用工具次数',
    idempotency_key VARCHAR(100) NOT NULL COMMENT '用户侧创建幂等键',
    result_json JSON NULL COMMENT '任务最终结构化结果',
    error_code VARCHAR(64) NULL COMMENT '错误码',
    error_message VARCHAR(1000) NULL COMMENT '错误信息',
    started_at DATETIME(3) NULL COMMENT '首次工具调用时间',
    finished_at DATETIME(3) NULL COMMENT '任务结束时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_task_no (task_no),
    UNIQUE KEY uk_agent_task_user_idempotency (user_id, idempotency_key),
    KEY idx_agent_task_user_status (user_id, status, created_at),
    KEY idx_agent_task_thread_id (thread_id),
    KEY idx_agent_task_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Agent任务中心';

-- 二、Agent 节点/步骤日志。
CREATE TABLE IF NOT EXISTS agent_step_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id BIGINT NOT NULL COMMENT 'Agent任务ID',
    step_no INT NOT NULL COMMENT '任务内步骤序号',
    node_name VARCHAR(100) NOT NULL COMMENT '节点或工具名称',
    step_type VARCHAR(32) NOT NULL COMMENT 'TASK/TOOL/HUMAN_CONFIRMATION',
    status VARCHAR(24) NOT NULL COMMENT 'STARTED/SUCCEEDED/FAILED/WAITING/REJECTED',
    request_json JSON NULL COMMENT '步骤输入',
    response_json JSON NULL COMMENT '步骤输出',
    error_code VARCHAR(64) NULL COMMENT '错误码',
    error_message VARCHAR(1000) NULL COMMENT '错误信息',
    started_at DATETIME(3) NOT NULL COMMENT '开始时间',
    finished_at DATETIME(3) NULL COMMENT '结束时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_step_task_no (task_id, step_no),
    KEY idx_agent_step_task_time (task_id, created_at),
    KEY idx_agent_step_status (status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Agent节点和步骤日志';

-- 三、受控业务工具调用审计。
CREATE TABLE IF NOT EXISTS agent_tool_call_log (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id BIGINT NOT NULL COMMENT 'Agent任务ID',
    step_id BIGINT NOT NULL COMMENT '对应步骤日志ID',
    user_id BIGINT NOT NULL COMMENT '调用用户ID',
    tool_name VARCHAR(100) NOT NULL COMMENT '七个白名单工具之一',
    tool_category VARCHAR(16) NOT NULL COMMENT 'READ/WRITE',
    status VARCHAR(24) NOT NULL COMMENT 'RUNNING/SUCCEEDED/FAILED/REJECTED',
    idempotency_key VARCHAR(100) NULL COMMENT '写工具必填，读工具可空',
    request_json JSON NOT NULL COMMENT '工具结构化参数',
    response_json JSON NULL COMMENT '工具结构化结果',
    error_code VARCHAR(64) NULL COMMENT '错误码',
    error_message VARCHAR(1000) NULL COMMENT '错误信息',
    duration_ms BIGINT NULL COMMENT '执行耗时毫秒',
    started_at DATETIME(3) NOT NULL COMMENT '开始时间',
    finished_at DATETIME(3) NULL COMMENT '结束时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_tool_step (step_id),
    KEY idx_agent_tool_write_idempotency (user_id, tool_name, idempotency_key),
    KEY idx_agent_tool_task_time (task_id, created_at),
    KEY idx_agent_tool_name_status (tool_name, status, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Agent受控业务工具调用审计';

-- 四、写工具人工确认记录。
CREATE TABLE IF NOT EXISTS agent_write_confirmation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    task_id BIGINT NOT NULL COMMENT 'Agent任务ID',
    user_id BIGINT NOT NULL COMMENT '请求及确认用户ID',
    tool_name VARCHAR(100) NOT NULL COMMENT '写工具名称',
    idempotency_key VARCHAR(100) NOT NULL COMMENT '写操作幂等键',
    request_json JSON NOT NULL COMMENT '待确认的完整写参数',
    summary VARCHAR(1000) NOT NULL COMMENT '供用户确认的摘要',
    status VARCHAR(24) NOT NULL DEFAULT 'PENDING'
        COMMENT 'PENDING/EXECUTED/REJECTED',
    result_business_type VARCHAR(64) NULL COMMENT '执行后业务对象类型',
    result_business_id BIGINT NULL COMMENT '执行后业务对象ID',
    confirmed_at DATETIME(3) NULL COMMENT '确认时间',
    executed_at DATETIME(3) NULL COMMENT '执行完成时间',
    rejected_at DATETIME(3) NULL COMMENT '拒绝时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_agent_confirmation_task_key (task_id, idempotency_key),
    KEY idx_agent_confirmation_user_status (user_id, status, created_at),
    KEY idx_agent_confirmation_task (task_id, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='Agent写工具人工确认记录';

-- 五、执行后验收。
SHOW CREATE TABLE agent_task;
SHOW CREATE TABLE agent_step_log;
SHOW CREATE TABLE agent_tool_call_log;
SHOW CREATE TABLE agent_write_confirmation;

SELECT
    (SELECT COUNT(*) FROM agent_task) AS agent_task_count,
    (SELECT COUNT(*) FROM agent_step_log) AS agent_step_count,
    (SELECT COUNT(*) FROM agent_tool_call_log) AS agent_tool_call_count,
    (SELECT COUNT(*) FROM agent_write_confirmation) AS agent_confirmation_count;
