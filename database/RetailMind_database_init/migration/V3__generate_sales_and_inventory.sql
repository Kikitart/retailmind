USE retailmind;
SET NAMES utf8mb4;

TRUNCATE TABLE inventory;
TRUNCATE TABLE sales_daily;

-- 生成最近180天：8家门店 × 120个商品 × 180天 = 172800条销售汇总。
INSERT INTO sales_daily
(store_id, product_id, sale_date, sale_quantity, sale_amount)
SELECT
    x.store_id,
    x.product_id,
    x.sale_date,
    x.sale_quantity,
    ROUND(x.sale_quantity * x.sale_price, 2)
FROM (
    SELECT
        s.id AS store_id,
        p.id AS product_id,
        DATE_SUB(CURDATE(), INTERVAL d.n DAY) AS sale_date,
        p.sale_price,
        GREATEST(
            0,
            CASE p.category_id
                WHEN 1 THEN 14
                WHEN 2 THEN 8
                WHEN 3 THEN 10
                WHEN 4 THEN 9
                WHEN 5 THEN 4
                WHEN 6 THEN 3
                WHEN 7 THEN 5
                WHEN 8 THEN 3
                ELSE 2
            END
            + CASE s.id
                WHEN 1 THEN 3
                WHEN 2 THEN 2
                WHEN 3 THEN 1
                WHEN 4 THEN 1
                WHEN 5 THEN 0
                WHEN 6 THEN 0
                WHEN 7 THEN 2
                WHEN 8 THEN -1
                ELSE 0
              END
            + (MOD(s.id * 17 + p.id * 13 + d.n * 7, 5) - 2)
            + CASE
                WHEN DAYOFWEEK(DATE_SUB(CURDATE(), INTERVAL d.n DAY)) IN (1, 7)
                    THEN CASE
                        WHEN p.category_id IN (1, 4) THEN 4
                        WHEN p.category_id = 3 THEN 2
                        ELSE 1
                    END
                ELSE 0
              END
            + CASE
                WHEN d.n < 30 AND s.id = 1 AND p.id IN (1, 2, 3, 4, 5) THEN 3
                WHEN d.n < 21 AND s.id = 4 AND p.id BETWEEN 31 AND 35 THEN -3
                ELSE 0
              END
        ) AS sale_quantity
    FROM store s
    CROSS JOIN product p
    CROSS JOIN (
        SELECT 0 AS n
        UNION ALL SELECT 1
        UNION ALL SELECT 2
        UNION ALL SELECT 3
        UNION ALL SELECT 4
        UNION ALL SELECT 5
        UNION ALL SELECT 6
        UNION ALL SELECT 7
        UNION ALL SELECT 8
        UNION ALL SELECT 9
        UNION ALL SELECT 10
        UNION ALL SELECT 11
        UNION ALL SELECT 12
        UNION ALL SELECT 13
        UNION ALL SELECT 14
        UNION ALL SELECT 15
        UNION ALL SELECT 16
        UNION ALL SELECT 17
        UNION ALL SELECT 18
        UNION ALL SELECT 19
        UNION ALL SELECT 20
        UNION ALL SELECT 21
        UNION ALL SELECT 22
        UNION ALL SELECT 23
        UNION ALL SELECT 24
        UNION ALL SELECT 25
        UNION ALL SELECT 26
        UNION ALL SELECT 27
        UNION ALL SELECT 28
        UNION ALL SELECT 29
        UNION ALL SELECT 30
        UNION ALL SELECT 31
        UNION ALL SELECT 32
        UNION ALL SELECT 33
        UNION ALL SELECT 34
        UNION ALL SELECT 35
        UNION ALL SELECT 36
        UNION ALL SELECT 37
        UNION ALL SELECT 38
        UNION ALL SELECT 39
        UNION ALL SELECT 40
        UNION ALL SELECT 41
        UNION ALL SELECT 42
        UNION ALL SELECT 43
        UNION ALL SELECT 44
        UNION ALL SELECT 45
        UNION ALL SELECT 46
        UNION ALL SELECT 47
        UNION ALL SELECT 48
        UNION ALL SELECT 49
        UNION ALL SELECT 50
        UNION ALL SELECT 51
        UNION ALL SELECT 52
        UNION ALL SELECT 53
        UNION ALL SELECT 54
        UNION ALL SELECT 55
        UNION ALL SELECT 56
        UNION ALL SELECT 57
        UNION ALL SELECT 58
        UNION ALL SELECT 59
        UNION ALL SELECT 60
        UNION ALL SELECT 61
        UNION ALL SELECT 62
        UNION ALL SELECT 63
        UNION ALL SELECT 64
        UNION ALL SELECT 65
        UNION ALL SELECT 66
        UNION ALL SELECT 67
        UNION ALL SELECT 68
        UNION ALL SELECT 69
        UNION ALL SELECT 70
        UNION ALL SELECT 71
        UNION ALL SELECT 72
        UNION ALL SELECT 73
        UNION ALL SELECT 74
        UNION ALL SELECT 75
        UNION ALL SELECT 76
        UNION ALL SELECT 77
        UNION ALL SELECT 78
        UNION ALL SELECT 79
        UNION ALL SELECT 80
        UNION ALL SELECT 81
        UNION ALL SELECT 82
        UNION ALL SELECT 83
        UNION ALL SELECT 84
        UNION ALL SELECT 85
        UNION ALL SELECT 86
        UNION ALL SELECT 87
        UNION ALL SELECT 88
        UNION ALL SELECT 89
        UNION ALL SELECT 90
        UNION ALL SELECT 91
        UNION ALL SELECT 92
        UNION ALL SELECT 93
        UNION ALL SELECT 94
        UNION ALL SELECT 95
        UNION ALL SELECT 96
        UNION ALL SELECT 97
        UNION ALL SELECT 98
        UNION ALL SELECT 99
        UNION ALL SELECT 100
        UNION ALL SELECT 101
        UNION ALL SELECT 102
        UNION ALL SELECT 103
        UNION ALL SELECT 104
        UNION ALL SELECT 105
        UNION ALL SELECT 106
        UNION ALL SELECT 107
        UNION ALL SELECT 108
        UNION ALL SELECT 109
        UNION ALL SELECT 110
        UNION ALL SELECT 111
        UNION ALL SELECT 112
        UNION ALL SELECT 113
        UNION ALL SELECT 114
        UNION ALL SELECT 115
        UNION ALL SELECT 116
        UNION ALL SELECT 117
        UNION ALL SELECT 118
        UNION ALL SELECT 119
        UNION ALL SELECT 120
        UNION ALL SELECT 121
        UNION ALL SELECT 122
        UNION ALL SELECT 123
        UNION ALL SELECT 124
        UNION ALL SELECT 125
        UNION ALL SELECT 126
        UNION ALL SELECT 127
        UNION ALL SELECT 128
        UNION ALL SELECT 129
        UNION ALL SELECT 130
        UNION ALL SELECT 131
        UNION ALL SELECT 132
        UNION ALL SELECT 133
        UNION ALL SELECT 134
        UNION ALL SELECT 135
        UNION ALL SELECT 136
        UNION ALL SELECT 137
        UNION ALL SELECT 138
        UNION ALL SELECT 139
        UNION ALL SELECT 140
        UNION ALL SELECT 141
        UNION ALL SELECT 142
        UNION ALL SELECT 143
        UNION ALL SELECT 144
        UNION ALL SELECT 145
        UNION ALL SELECT 146
        UNION ALL SELECT 147
        UNION ALL SELECT 148
        UNION ALL SELECT 149
        UNION ALL SELECT 150
        UNION ALL SELECT 151
        UNION ALL SELECT 152
        UNION ALL SELECT 153
        UNION ALL SELECT 154
        UNION ALL SELECT 155
        UNION ALL SELECT 156
        UNION ALL SELECT 157
        UNION ALL SELECT 158
        UNION ALL SELECT 159
        UNION ALL SELECT 160
        UNION ALL SELECT 161
        UNION ALL SELECT 162
        UNION ALL SELECT 163
        UNION ALL SELECT 164
        UNION ALL SELECT 165
        UNION ALL SELECT 166
        UNION ALL SELECT 167
        UNION ALL SELECT 168
        UNION ALL SELECT 169
        UNION ALL SELECT 170
        UNION ALL SELECT 171
        UNION ALL SELECT 172
        UNION ALL SELECT 173
        UNION ALL SELECT 174
        UNION ALL SELECT 175
        UNION ALL SELECT 176
        UNION ALL SELECT 177
        UNION ALL SELECT 178
        UNION ALL SELECT 179
    ) d
    WHERE s.enabled = 1
      AND p.enabled = 1
) x;

-- 注入6组“持续零销量”场景。
UPDATE sales_daily
SET sale_quantity = 0,
    sale_amount = 0
WHERE (store_id, product_id) IN (
    (8,120), (7,119), (6,118), (5,117), (4,116), (3,115)
);

-- 根据最近14天平均销量生成默认安全库存。
INSERT INTO inventory
(store_id, product_id, current_quantity, in_transit_quantity, reserved_quantity)
SELECT
    s.id,
    p.id,
    CASE
        WHEN COALESCE(a.avg_daily_sales, 0) = 0 THEN 20
        ELSE CEIL(
            a.avg_daily_sales
            * (sp.lead_time_days + sp.safety_stock_days + 5)
        ) + MOD(s.id + p.id, 7)
    END AS current_quantity,
    CASE
        WHEN MOD(s.id * 11 + p.id, 97) = 0 THEN sp.pack_size * 2
        ELSE 0
    END AS in_transit_quantity,
    CASE
        WHEN COALESCE(a.avg_daily_sales, 0) = 0 THEN 0
        ELSE MOD(s.id + p.id, 3)
    END AS reserved_quantity
FROM store s
CROSS JOIN product p
JOIN supplier_product sp ON sp.product_id = p.id AND sp.enabled = 1
LEFT JOIN (
    SELECT
        store_id,
        product_id,
        AVG(sale_quantity) AS avg_daily_sales
    FROM sales_daily
    WHERE sale_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 13 DAY) AND CURDATE()
    GROUP BY store_id, product_id
) a ON a.store_id = s.id AND a.product_id = p.id;

-- 12条高风险：可售天数小于等于交货周期。
UPDATE inventory i
JOIN supplier_product sp ON sp.product_id = i.product_id
JOIN (
    SELECT store_id, product_id, AVG(sale_quantity) AS avg_daily_sales
    FROM sales_daily
    WHERE sale_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 13 DAY) AND CURDATE()
    GROUP BY store_id, product_id
) a ON a.store_id = i.store_id AND a.product_id = i.product_id
SET
    i.current_quantity = GREATEST(1, FLOOR(a.avg_daily_sales * sp.lead_time_days * 0.60)),
    i.in_transit_quantity = 0,
    i.reserved_quantity = 0
WHERE
    (i.store_id = 1 AND i.product_id BETWEEN 1 AND 4)
 OR (i.store_id = 2 AND i.product_id BETWEEN 16 AND 18)
 OR (i.store_id = 3 AND i.product_id BETWEEN 31 AND 33)
 OR (i.store_id = 4 AND i.product_id BETWEEN 46 AND 47);

-- 24条中风险：可售天数位于“交货周期”和“交货周期+安全库存天数”之间。
UPDATE inventory i
JOIN supplier_product sp ON sp.product_id = i.product_id
JOIN (
    SELECT store_id, product_id, AVG(sale_quantity) AS avg_daily_sales
    FROM sales_daily
    WHERE sale_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 13 DAY) AND CURDATE()
    GROUP BY store_id, product_id
) a ON a.store_id = i.store_id AND a.product_id = i.product_id
SET
    i.current_quantity = GREATEST(
        1,
        CEIL(a.avg_daily_sales * (sp.lead_time_days + sp.safety_stock_days * 0.50))
    ),
    i.in_transit_quantity = 0,
    i.reserved_quantity = 0
WHERE
    (i.store_id = 5 AND i.product_id BETWEEN 1 AND 8)
 OR (i.store_id = 6 AND i.product_id BETWEEN 16 AND 23)
 OR (i.store_id = 7 AND i.product_id BETWEEN 31 AND 38);

-- 固定演示场景A：上海徐汇店可乐500ml，原始补货缺口约44件，
-- 每箱20件，最终向上取整为60件；同时因交货周期为5天而属于高风险。
UPDATE inventory i
JOIN supplier_product sp ON sp.product_id = i.product_id
JOIN (
    SELECT store_id, product_id, AVG(sale_quantity) AS avg_daily_sales
    FROM sales_daily
    WHERE sale_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 13 DAY) AND CURDATE()
    GROUP BY store_id, product_id
) a ON a.store_id = i.store_id AND a.product_id = i.product_id
SET
    i.current_quantity = GREATEST(
        1,
        CEIL(a.avg_daily_sales * (sp.lead_time_days + sp.safety_stock_days) - 44)
    ),
    i.in_transit_quantity = 0,
    i.reserved_quantity = 0
WHERE i.store_id = 1 AND i.product_id = 1;

-- 固定演示场景B：上海徐汇店橙汁1L，原始缺口约18件，
-- 最小起订量40件、整箱10件，最终建议40件。
UPDATE inventory i
JOIN supplier_product sp ON sp.product_id = i.product_id
JOIN (
    SELECT store_id, product_id, AVG(sale_quantity) AS avg_daily_sales
    FROM sales_daily
    WHERE sale_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 13 DAY) AND CURDATE()
    GROUP BY store_id, product_id
) a ON a.store_id = i.store_id AND a.product_id = i.product_id
SET
    i.current_quantity = GREATEST(
        1,
        CEIL(a.avg_daily_sales * (sp.lead_time_days + sp.safety_stock_days) - 18)
    ),
    i.in_transit_quantity = 0,
    i.reserved_quantity = 0
WHERE i.store_id = 1 AND i.product_id = 2;

-- 固定演示场景C：杭州西湖店矿泉水550ml当前库存很低，
-- 但存在足量在途库存，因此整体风险被缓解。
UPDATE inventory i
JOIN supplier_product sp ON sp.product_id = i.product_id
JOIN (
    SELECT store_id, product_id, AVG(sale_quantity) AS avg_daily_sales
    FROM sales_daily
    WHERE sale_date BETWEEN DATE_SUB(CURDATE(), INTERVAL 13 DAY) AND CURDATE()
    GROUP BY store_id, product_id
) a ON a.store_id = i.store_id AND a.product_id = i.product_id
SET
    i.current_quantity = 3,
    i.in_transit_quantity = CEIL(
        a.avg_daily_sales * (sp.lead_time_days + sp.safety_stock_days + 2)
    ),
    i.reserved_quantity = 0
WHERE i.store_id = 3 AND i.product_id = 3;

ANALYZE TABLE sales_daily;
ANALYZE TABLE inventory;
