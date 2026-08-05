-- RetailMind 阶段一：需求预测与库存风险中心升级
-- 适用数据库：MySQL 8.4
-- 执行方式：在 retailmind 数据库中执行一次；脚本不会清空或修改现有业务表数据。

USE retailmind;

-- 一、执行前检查：正常情况下下面两张表尚不存在。
SELECT TABLE_NAME
FROM information_schema.TABLES
WHERE TABLE_SCHEMA = DATABASE()
  AND TABLE_NAME IN ('demand_forecast', 'forecast_evaluation');

-- 二、需求预测结果表。
CREATE TABLE IF NOT EXISTS demand_forecast (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    store_id BIGINT NOT NULL COMMENT '门店ID',
    product_id BIGINT NOT NULL COMMENT '商品ID',
    forecast_date DATE NOT NULL COMMENT '预测周期开始日期',
    horizon_days INT NOT NULL COMMENT '预测周期，7或14天',
    method VARCHAR(40) NOT NULL COMMENT 'MOVING_AVERAGE或WEIGHTED_MOVING_AVERAGE',
    history_start_date DATE NOT NULL COMMENT '历史数据开始日期',
    history_end_date DATE NOT NULL COMMENT '历史数据结束日期',
    history_days INT NOT NULL COMMENT '实际参与计算的历史天数',
    history_total_quantity INT NOT NULL DEFAULT 0 COMMENT '历史总销量',
    history_average_daily_sales DECIMAL(14,4) NOT NULL DEFAULT 0 COMMENT '历史日均销量',
    forecast_daily_average DECIMAL(14,4) NOT NULL DEFAULT 0 COMMENT '预测日均销量',
    forecast_quantity INT NOT NULL DEFAULT 0 COMMENT '预测周期总需求量',
    data_sufficient TINYINT(1) NOT NULL DEFAULT 0 COMMENT '历史数据是否达到14天',
    calculation_detail VARCHAR(1000) NOT NULL COMMENT '可解释计算过程',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_demand_forecast_natural (
        store_id,
        product_id,
        forecast_date,
        horizon_days,
        method
    ),
    KEY idx_demand_forecast_store_date (store_id, forecast_date),
    KEY idx_demand_forecast_product_date (product_id, forecast_date),
    KEY idx_demand_forecast_created_at (created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='门店商品需求预测结果';

-- 三、预测误差评估表。每条预测只保留一条最新评估结果，重复评估会更新。
CREATE TABLE IF NOT EXISTS forecast_evaluation (
    id BIGINT NOT NULL AUTO_INCREMENT COMMENT '主键',
    forecast_id BIGINT NOT NULL COMMENT '需求预测记录ID',
    actual_start_date DATE NOT NULL COMMENT '实际销量统计开始日期',
    actual_end_date DATE NOT NULL COMMENT '实际销量统计结束日期',
    actual_quantity INT NOT NULL DEFAULT 0 COMMENT '实际销量',
    absolute_error INT NOT NULL DEFAULT 0 COMMENT '绝对误差',
    percentage_error DECIMAL(10,2) NULL COMMENT '百分比误差，实际销量为0时可为空',
    evaluated_at DATETIME(3) NOT NULL COMMENT '评估时间',
    created_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    updated_at DATETIME(3) NOT NULL DEFAULT CURRENT_TIMESTAMP(3)
        ON UPDATE CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_forecast_evaluation_forecast (forecast_id),
    KEY idx_forecast_evaluation_evaluated_at (evaluated_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_0900_ai_ci
  COMMENT='需求预测误差评估';

-- 四、执行后验收。
SHOW CREATE TABLE demand_forecast;
SHOW CREATE TABLE forecast_evaluation;

SELECT
    (SELECT COUNT(*) FROM demand_forecast) AS demand_forecast_count,
    (SELECT COUNT(*) FROM forecast_evaluation) AS forecast_evaluation_count;
