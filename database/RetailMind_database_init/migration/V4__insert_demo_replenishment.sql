USE retailmind;
SET NAMES utf8mb4;
START TRANSACTION;

DELETE FROM approval_record;
DELETE FROM replenishment_item;
DELETE FROM replenishment_plan;

INSERT INTO replenishment_plan
(id, plan_no, store_id, created_by, source_type, source_task_id, status,
 total_items, total_quantity, estimated_amount, remark, submitted_at,
 completed_at, created_at)
VALUES
(1,'RP-202607-0001',1,1,'AGENT',NULL,'DRAFT',0,0,0,'Agent生成的徐汇店饮料补货草稿',NULL,NULL,DATE_SUB(NOW(3), INTERVAL 6 DAY)),
(2,'RP-202607-0002',2,2,'MANUAL',NULL,'PENDING',0,0,0,'浦东店乳制品补货申请',DATE_SUB(NOW(3), INTERVAL 2 DAY),NULL,DATE_SUB(NOW(3), INTERVAL 5 DAY)),
(3,'RP-202607-0003',3,1,'AGENT',NULL,'APPROVED',0,0,0,'西湖店方便食品补货计划',DATE_SUB(NOW(3), INTERVAL 2 DAY),DATE_SUB(NOW(3), INTERVAL 1 DAY),DATE_SUB(NOW(3), INTERVAL 4 DAY)),
(4,'RP-202607-0004',4,2,'MANUAL',NULL,'REJECTED',0,0,0,'滨江店零食补货申请',DATE_SUB(NOW(3), INTERVAL 2 DAY),DATE_SUB(NOW(3), INTERVAL 1 DAY),DATE_SUB(NOW(3), INTERVAL 3 DAY)),
(5,'RP-202607-0005',5,1,'AGENT',NULL,'APPROVED',0,0,0,'鼓楼店粮油补货计划',DATE_SUB(NOW(3), INTERVAL 2 DAY),DATE_SUB(NOW(3), INTERVAL 1 DAY),DATE_SUB(NOW(3), INTERVAL 2 DAY)),
(6,'RP-202607-0006',6,2,'MANUAL',NULL,'DRAFT',0,0,0,'建邺店日用品补货草稿',NULL,NULL,DATE_SUB(NOW(3), INTERVAL 1 DAY));

INSERT INTO replenishment_item
(id, plan_id, product_id, supplier_id, suggested_quantity, requested_quantity,
 approved_quantity, unit_purchase_price, reason, calc_snapshot)
VALUES
(1,1,1,1,60,60,NULL,2.20,'高风险且整箱向上取整',JSON_OBJECT('leadTimeDays',5,'safetyStockDays',2,'packSize',20,'minOrderQty',40,'generatedForDemo',TRUE)),
(2,1,2,1,40,40,NULL,6.50,'达到最小起订量',JSON_OBJECT('leadTimeDays',6,'safetyStockDays',1,'packSize',10,'minOrderQty',40,'generatedForDemo',TRUE)),
(3,2,16,4,48,48,NULL,2.72,'近期销量持续增长',JSON_OBJECT('leadTimeDays',4,'safetyStockDays',4,'packSize',20,'minOrderQty',20,'generatedForDemo',TRUE)),
(4,2,17,5,36,36,NULL,3.79,'库存低于安全线',JSON_OBJECT('leadTimeDays',7,'safetyStockDays',5,'packSize',24,'minOrderQty',24,'generatedForDemo',TRUE)),
(5,2,18,6,24,24,NULL,4.19,'交货周期较长',JSON_OBJECT('leadTimeDays',4,'safetyStockDays',2,'packSize',6,'minOrderQty',6,'generatedForDemo',TRUE)),
(6,3,31,7,60,60,60,3.10,'高风险方便食品',JSON_OBJECT('leadTimeDays',2,'safetyStockDays',4,'packSize',24,'minOrderQty',24,'generatedForDemo',TRUE)),
(7,3,32,8,40,40,40,3.34,'补足安全库存',JSON_OBJECT('leadTimeDays',5,'safetyStockDays',5,'packSize',6,'minOrderQty',6,'generatedForDemo',TRUE)),
(8,3,33,9,30,30,30,3.76,'近期周末销量上升',JSON_OBJECT('leadTimeDays',2,'safetyStockDays',2,'packSize',10,'minOrderQty',10,'generatedForDemo',TRUE)),
(9,4,46,10,40,40,0,4.37,'采购管理员认为现有在途库存足够',JSON_OBJECT('leadTimeDays',6,'safetyStockDays',4,'packSize',6,'minOrderQty',6,'generatedForDemo',TRUE)),
(10,4,47,11,24,24,0,4.34,'驳回并要求下周复核',JSON_OBJECT('leadTimeDays',3,'safetyStockDays',5,'packSize',10,'minOrderQty',10,'generatedForDemo',TRUE)),
(11,5,61,1,20,20,20,43.65,'粮油类安全库存补充',JSON_OBJECT('leadTimeDays',4,'safetyStockDays',4,'packSize',10,'minOrderQty',10,'generatedForDemo',TRUE)),
(12,5,62,2,20,20,20,12.12,'供应商集中配送',JSON_OBJECT('leadTimeDays',7,'safetyStockDays',5,'packSize',12,'minOrderQty',12,'generatedForDemo',TRUE)),
(13,5,63,3,12,12,12,12.61,'按整箱采购',JSON_OBJECT('leadTimeDays',4,'safetyStockDays',2,'packSize',20,'minOrderQty',20,'generatedForDemo',TRUE)),
(14,6,76,4,30,30,NULL,11.64,'日用品常规补货',JSON_OBJECT('leadTimeDays',2,'safetyStockDays',4,'packSize',12,'minOrderQty',12,'generatedForDemo',TRUE)),
(15,6,77,5,24,24,NULL,6.33,'库存接近预警线',JSON_OBJECT('leadTimeDays',5,'safetyStockDays',5,'packSize',20,'minOrderQty',20,'generatedForDemo',TRUE));

UPDATE replenishment_plan p
JOIN (
    SELECT
        plan_id,
        COUNT(*) AS total_items,
        SUM(requested_quantity) AS total_quantity,
        SUM(requested_quantity * unit_purchase_price) AS estimated_amount
    FROM replenishment_item
    GROUP BY plan_id
) x ON x.plan_id = p.id
SET
    p.total_items = x.total_items,
    p.total_quantity = x.total_quantity,
    p.estimated_amount = x.estimated_amount;

INSERT INTO approval_record
(id, plan_id, operator_id, action_type, opinion, created_at)
VALUES
(1,2,2,'SUBMIT','提交采购审批',DATE_SUB(NOW(3),INTERVAL 2 DAY)),
(2,3,1,'SUBMIT','提交采购审批',DATE_SUB(NOW(3),INTERVAL 3 DAY)),
(3,3,3,'APPROVE','数量合理，同意补货',DATE_SUB(NOW(3),INTERVAL 1 DAY)),
(4,4,2,'SUBMIT','提交采购审批',DATE_SUB(NOW(3),INTERVAL 3 DAY)),
(5,4,4,'REJECT','在途库存尚未入库，暂缓补货',DATE_SUB(NOW(3),INTERVAL 1 DAY)),
(6,5,1,'SUBMIT','提交采购审批',DATE_SUB(NOW(3),INTERVAL 4 DAY)),
(7,5,3,'APPROVE','同意按计划补货',DATE_SUB(NOW(3),INTERVAL 2 DAY));

COMMIT;
