USE retailmind;
SET NAMES utf8mb4;

-- 1. 各表数据量
SELECT 'sys_role' AS table_name, COUNT(*) AS row_count FROM sys_role
UNION ALL SELECT 'sys_user', COUNT(*) FROM sys_user
UNION ALL SELECT 'store', COUNT(*) FROM store
UNION ALL SELECT 'product_category', COUNT(*) FROM product_category
UNION ALL SELECT 'product', COUNT(*) FROM product
UNION ALL SELECT 'supplier', COUNT(*) FROM supplier
UNION ALL SELECT 'supplier_product', COUNT(*) FROM supplier_product
UNION ALL SELECT 'inventory', COUNT(*) FROM inventory
UNION ALL SELECT 'sales_daily', COUNT(*) FROM sales_daily
UNION ALL SELECT 'replenishment_plan', COUNT(*) FROM replenishment_plan
UNION ALL SELECT 'replenishment_item', COUNT(*) FROM replenishment_item
UNION ALL SELECT 'approval_record', COUNT(*) FROM approval_record
UNION ALL SELECT 'agent_conversation', COUNT(*) FROM agent_conversation
UNION ALL SELECT 'agent_message', COUNT(*) FROM agent_message
UNION ALL SELECT 'agent_task', COUNT(*) FROM agent_task
UNION ALL SELECT 'agent_step_log', COUNT(*) FROM agent_step_log;

-- 2. 销售日期范围与理论数据量
SELECT
    MIN(sale_date) AS min_sale_date,
    MAX(sale_date) AS max_sale_date,
    DATEDIFF(MAX(sale_date), MIN(sale_date)) + 1 AS covered_days,
    COUNT(*) AS total_rows,
    COUNT(DISTINCT store_id) AS store_count,
    COUNT(DISTINCT product_id) AS product_count
FROM sales_daily;

-- 3. 按业务规则计算当前风险分布
WITH recent_sales AS (
    SELECT
        store_id,
        product_id,
        AVG(sale_quantity) AS avg_daily_sales
    FROM sales_daily
    WHERE sale_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 13 DAY) AND CURDATE()
    GROUP BY store_id, product_id
),
risk_data AS (
    SELECT
        i.store_id,
        i.product_id,
        r.avg_daily_sales,
        i.current_quantity + i.in_transit_quantity - i.reserved_quantity AS available_quantity,
        sp.lead_time_days,
        sp.safety_stock_days,
        CASE
            WHEN r.avg_daily_sales IS NULL OR r.avg_daily_sales = 0 THEN NULL
            ELSE (
                i.current_quantity + i.in_transit_quantity - i.reserved_quantity
            ) / r.avg_daily_sales
        END AS sellable_days
    FROM inventory i
    JOIN supplier_product sp ON sp.product_id = i.product_id
    LEFT JOIN recent_sales r
        ON r.store_id = i.store_id AND r.product_id = i.product_id
)
SELECT
    CASE
        WHEN avg_daily_sales IS NULL OR avg_daily_sales = 0 THEN 'NO_SALES'
        WHEN sellable_days <= lead_time_days THEN 'HIGH'
        WHEN sellable_days <= lead_time_days + safety_stock_days THEN 'MEDIUM'
        ELSE 'LOW'
    END AS risk_level,
    COUNT(*) AS item_count
FROM risk_data
GROUP BY risk_level
ORDER BY FIELD(risk_level, 'HIGH', 'MEDIUM', 'LOW', 'NO_SALES');

-- 4. 固定演示场景检查
WITH recent_sales AS (
    SELECT
        store_id,
        product_id,
        AVG(sale_quantity) AS avg_daily_sales
    FROM sales_daily
    WHERE sale_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 13 DAY) AND CURDATE()
    GROUP BY store_id, product_id
)
SELECT
    s.store_name,
    p.product_name,
    ROUND(r.avg_daily_sales, 2) AS avg_daily_sales,
    i.current_quantity,
    i.in_transit_quantity,
    i.reserved_quantity,
    sp.lead_time_days,
    sp.safety_stock_days,
    sp.pack_size,
    sp.min_order_qty,
    ROUND(
        (i.current_quantity + i.in_transit_quantity - i.reserved_quantity)
        / NULLIF(r.avg_daily_sales, 0), 2
    ) AS sellable_days,
    GREATEST(
        0,
        CEIL(
            r.avg_daily_sales * (sp.lead_time_days + sp.safety_stock_days)
            - (i.current_quantity + i.in_transit_quantity - i.reserved_quantity)
        )
    ) AS raw_replenishment_qty,
    CASE
        WHEN r.avg_daily_sales = 0 THEN 0
        ELSE CEIL(
            GREATEST(
                sp.min_order_qty,
                GREATEST(
                    0,
                    CEIL(
                        r.avg_daily_sales * (sp.lead_time_days + sp.safety_stock_days)
                        - (i.current_quantity + i.in_transit_quantity - i.reserved_quantity)
                    )
                )
            ) / sp.pack_size
        ) * sp.pack_size
    END AS final_replenishment_qty
FROM inventory i
JOIN store s ON s.id = i.store_id
JOIN product p ON p.id = i.product_id
JOIN supplier_product sp ON sp.product_id = i.product_id
JOIN recent_sales r ON r.store_id = i.store_id AND r.product_id = i.product_id
WHERE (i.store_id, i.product_id) IN ((1,1),(1,2),(3,3))
ORDER BY i.store_id, i.product_id;

-- 5. 补货计划状态分布
SELECT status, COUNT(*) AS plan_count
FROM replenishment_plan
GROUP BY status
ORDER BY FIELD(status, 'DRAFT','PENDING','APPROVED','REJECTED','CANCELLED');

-- 6. 外键孤立数据检查，正常结果全部为0
SELECT
    (SELECT COUNT(*) FROM sys_user u
        LEFT JOIN sys_role r ON r.id = u.role_id
        WHERE r.id IS NULL) AS orphan_user_role,
    (SELECT COUNT(*) FROM product p
        LEFT JOIN product_category c ON c.id = p.category_id
        WHERE c.id IS NULL) AS orphan_product_category,
    (SELECT COUNT(*) FROM inventory i
        LEFT JOIN store s ON s.id = i.store_id
        LEFT JOIN product p ON p.id = i.product_id
        WHERE s.id IS NULL OR p.id IS NULL) AS orphan_inventory,
    (SELECT COUNT(*) FROM sales_daily sd
        LEFT JOIN store s ON s.id = sd.store_id
        LEFT JOIN product p ON p.id = sd.product_id
        WHERE s.id IS NULL OR p.id IS NULL) AS orphan_sales,
    (SELECT COUNT(*) FROM replenishment_item ri
        LEFT JOIN replenishment_plan rp ON rp.id = ri.plan_id
        WHERE rp.id IS NULL) AS orphan_replenishment_item;

-- 7. 唯一组合重复检查，正常结果均无记录
SELECT store_id, product_id, COUNT(*) AS duplicate_count
FROM inventory
GROUP BY store_id, product_id
HAVING COUNT(*) > 1;

SELECT store_id, product_id, sale_date, COUNT(*) AS duplicate_count
FROM sales_daily
GROUP BY store_id, product_id, sale_date
HAVING COUNT(*) > 1;
