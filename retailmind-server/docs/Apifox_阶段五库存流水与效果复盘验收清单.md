# RetailMind 阶段五：库存流水与效果复盘 Apifox 验收清单

## 1. 前置条件

1. 阶段一至阶段四已经覆盖并验收。
2. 执行 `database/migration/V20260731_05__phase5_inventory_trace_review.sql`。
3. 覆盖阶段五增量文件并执行 `mvn clean test`。
4. 后端正常启动。
5. 准备 `operator01` 与 `buyer01` Token；正式采购角色为 `PURCHASER`。

统一 Header：

```text
Authorization: Bearer {{buyerToken}}
Content-Type: application/json
```

重要说明：阶段五不会反推阶段五启用前的历史库存流水。以下验收应使用阶段五启动后新发生的业务操作。

---

## 2. 人工盘点调整并生成流水

先查询库存：

```sql
SELECT current_quantity, in_transit_quantity, reserved_quantity
FROM inventory
WHERE store_id = 1 AND product_id = 1;
```

使用 `buyer01`：

```http
POST /api/inventory-transactions/manual-adjustments
```

```json
{
  "storeId": 1,
  "productId": 1,
  "changeQuantity": 5,
  "idempotencyKey": "PHASE5-STOCKTAKE-001",
  "reason": "阶段五验收：盘点多出5件"
}
```

检查：

- `transactionType=MANUAL_ADJUSTMENT`；
- `changeQuantity=5`；
- `afterQuantity=beforeQuantity+5`；
- 在途和预留数量前后不变；
- `businessType=MANUAL_ADJUSTMENT`；
- `operatorName` 为当前采购管理员；
- inventory.current_quantity 实际增加 5。

---

## 3. 人工调整幂等

完整重复第 2 步，保持幂等号和参数不变。

检查：

- 返回第一次生成的流水 ID；
- inventory.current_quantity 不再次增加；
- `inventory_transaction` 不新增第二条相同幂等号记录。

然后保持幂等号不变，将 `changeQuantity` 改为 6。

预期：提示该幂等号已用于其他库存调整请求，库存不变化。

---

## 4. 非采购角色禁止人工调整

使用 `operator01` 调用：

```http
POST /api/inventory-transactions/manual-adjustments
```

预期：HTTP 403，库存和流水均不变化。

---

## 5. 库存流水列表和筛选

```http
GET /api/inventory-transactions?page=1&size=20
```

支持参数：

```text
storeId
productId
transactionType
businessType
businessId
keyword
startDate
endDate
```

示例：

```http
GET /api/inventory-transactions?storeId=1&productId=1&transactionType=MANUAL_ADJUSTMENT&page=1&size=20
```

检查：

- 返回门店名、商品编码、商品名和操作人；
- 返回当前、在途、预留三组 before/change/after；
- 按 occurredAt 倒序；
- 非法 `transactionType` 被拦截；
- startDate 晚于 endDate 被拦截。

详情：

```http
GET /api/inventory-transactions/{transactionId}
```

---

## 6. 采购发货流水

准备一张阶段五启动后新生成的采购单，并完成：

```text
APPROVED 补货计划
→ 生成采购单
→ confirm
→ ship
```

发货后查询：

```http
GET /api/inventory-transactions?businessType=PURCHASE_ORDER&businessId={orderId}
```

每个采购明细应有一条：

```text
transactionType=PURCHASE_IN_TRANSIT
current change=0
inTransit change=orderedQuantity
reserved change=0
```

重复调用 ship 应被状态机拦截，不能新增重复流水或重复增加在途库存。

---

## 7. 采购部分到货和最终入库流水

对同一采购单先部分到货：

```http
POST /api/purchase-orders/{orderId}/receive
```

```json
{
  "idempotencyKey": "PHASE5-INBOUND-{orderId}-01",
  "items": [
    {
      "purchaseOrderItemId": 1,
      "receivedQuantity": 60
    }
  ],
  "remark": "阶段五第一批入库"
}
```

查询流水，应出现：

```text
transactionType=PURCHASE_INBOUND
current change=+60
inTransit change=-60
```

第二批使用新幂等号入库剩余数量，再次查询应新增第二批流水。
重复第一批完全相同请求时，不得重复增加库存或新增流水。

---

## 8. 调拨审批、发货和收货流水

准备一张阶段五启动后新生成的调拨单，完成：

```text
DRAFT → PENDING → APPROVED → IN_TRANSIT → COMPLETED
```

按 `businessType=TRANSFER_ORDER&businessId={transferOrderId}` 查询。

审批通过后，调出门店应有：

```text
TRANSFER_RESERVATION
current change=0
reserved change=+approvedQuantity
```

发货后应有两条：

```text
调出门店 TRANSFER_OUT
current change=-approvedQuantity
reserved change=-approvedQuantity

调入门店 TRANSFER_IN_TRANSIT
current change=0
inTransit change=+approvedQuantity
```

收货后调入门店应有：

```text
TRANSFER_IN
current change=+approvedQuantity
inTransit change=-approvedQuantity
```

重复审批、发货或收货必须被原状态机拦截，不得新增重复流水。

---

## 9. 预测误差复盘准备

阶段五的预测复盘读取已有 `forecast_evaluation`，不编造评测结果。

先获取一条预测周期已经结束的预测记录，并使用阶段一原评估接口写入真实销量结果：

```http
POST /api/demand-forecasts/{forecastId}/evaluate
```

Body 按阶段一接口要求填写实际销量；完成后确认数据库存在：

```sql
SELECT fe.*, df.store_id, df.product_id, df.method, df.horizon_days
FROM forecast_evaluation fe
JOIN demand_forecast df ON df.id = fe.forecast_id
ORDER BY fe.id DESC;
```

---

## 10. 查询预测 MAE 与 MAPE

```http
GET /api/effect-reviews/forecasts?page=1&size=20
```

筛选示例：

```http
GET /api/effect-reviews/forecasts?storeId=1&productId=1&method=MOVING_AVERAGE&horizonDays=7&page=1&size=20
```

检查 summary：

- `evaluatedCount` 与筛选后评测记录数一致；
- `mae` 为 absoluteError 平均值；
- `mape` 只对 percentageError 非空样本求平均；
- actualQuantity=0 且 forecastQuantity=0 时，MAPE 按 0 计入；
- actualQuantity=0 且 forecastQuantity>0 时，样本参与 MAE、但从 MAPE 排除；
- `zeroActualExcludedCount` 正确统计被排除样本。

检查 records：

- 预测开始和结束日期；
- 预测方法中文名；
- 预测量、实际量、绝对误差、百分比误差；
- 评估时间。

---

## 11. 刷新补货效果：尚未到货

准备一张 `APPROVED` 补货计划，记录 `planId`，但先不要采购入库或调拨收货。

使用 `buyer01`：

```http
POST /api/effect-reviews/replenishments/{planId}/refresh
```

检查：

- 每个补货明细生成一条 effect；
- `actualReceivedQuantity=0`；
- `reviewStatus=NOT_STARTED`；
- 保存系统建议、申请和审批数量；
- 保存当前风险作为 afterRiskType；
- 重复 refresh 更新原记录，不新增重复 effect。

---

## 12. 刷新补货效果：部分到货

将该补货计划生成采购单，完成发货并部分入库后，再次调用：

```http
POST /api/effect-reviews/replenishments/{planId}/refresh
```

检查：

- `purchaseReceivedQuantity` 等于累计采购到货；
- 混合履约方案同时统计 `transferReceivedQuantity`；
- `actualReceivedQuantity=采购到货+调拨收货`；
- 实际到货小于应执行数量时 `reviewStatus=IN_PROGRESS`；
- `quantityDeviation=actualReceivedQuantity-suggestedQuantity`。

---

## 13. 刷新补货效果：完成执行

完成剩余采购入库和调拨收货，再次 refresh。

检查：

- 实际到货达到应执行数量后 `reviewStatus=COMPLETED`；
- afterRiskType 基于最新库存重新计算；
- `stillShortage=true` 仅对应 `STOCKOUT/LOW_STOCK`；
- `overstock=true` 仅对应 `OVERSTOCK`；
- `reviewSnapshot` 留存计算依据。

---

## 14. 补货效果列表、详情与权限

```http
GET /api/effect-reviews/replenishments?page=1&size=20
GET /api/effect-reviews/replenishments/{planId}
```

支持筛选：

```text
replenishmentPlanId
storeId
productId
reviewStatus
stillShortage
overstock
startDate
endDate
```

权限检查：

- PURCHASER 可查看全部；
- OPERATOR 只能查看自己创建计划的效果；
- OPERATOR 访问其他运营人员的 planId 应返回 403；
- OPERATOR 调用 refresh 应返回 403。

---

## 15. 决策方案采纳率

```http
GET /api/effect-reviews/decisions
```

可筛选：

```text
storeId
createdBy
startDate
endDate
```

检查：

- 未转换方案建议商品数正常，但采纳商品数和采纳数量为 0；
- `CONVERTED` 方案按 allocatedQuantity 统计采纳；
- `itemAdoptionRate=adoptedItemCount/suggestedItemCount*100`；
- `quantityAdoptionRate=adoptedQuantity/suggestedQuantity*100`；
- 调拨和采购计划数量分别统计；
- 实际调拨收货和采购到货分别统计；
- `executionCompletionRate=实际履约量/采纳数量*100`；
- OPERATOR 只能看到自己的方案。

---

## 16. 数据库最终核对

```sql
SELECT transaction_type, COUNT(*) AS row_count,
       SUM(change_quantity) AS current_net_change,
       SUM(in_transit_change_quantity) AS in_transit_net_change,
       SUM(reserved_change_quantity) AS reserved_net_change
FROM inventory_transaction
GROUP BY transaction_type
ORDER BY transaction_type;

SELECT replenishment_plan_id, replenishment_item_id,
       suggested_quantity, requested_quantity, approved_quantity,
       transfer_planned_quantity, purchase_received_quantity,
       transfer_received_quantity, actual_received_quantity,
       review_status, still_shortage, overstock
FROM replenishment_effect
ORDER BY id DESC;

SELECT idempotency_key, COUNT(*)
FROM inventory_transaction
GROUP BY idempotency_key
HAVING COUNT(*) > 1;

SELECT replenishment_item_id, COUNT(*)
FROM replenishment_effect
GROUP BY replenishment_item_id
HAVING COUNT(*) > 1;
```

后两条查询应返回空结果。

---

## 17. 阶段一至阶段四回归

至少重新检查：

- 登录、Token、401 和 403；
- 需求预测和库存风险接口；
- 预算方案生成和转换；
- 调拨审批、发货、收货；
- 补货提交和采购审批；
- 采购确认、发货、部分到货、最终入库；
- 重复操作和入库幂等仍然有效。
