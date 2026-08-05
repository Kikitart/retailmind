# RetailMind 阶段六：经营驾驶舱、定时任务与消息通知 Apifox 验收清单

## 1. 前置条件

1. 阶段一至阶段五已覆盖并验收。
2. 已执行：

```text
database/migration/V20260801_06__phase6_dashboard_scheduler_notification.sql
```

3. 后端正常启动。
4. `GET /actuator/health` 中 `db`、`redis`、`rabbit` 均为 `UP`。
5. 准备两个 Token：
   - `operator01` 保存为 `operatorToken`
   - `buyer01` 保存为 `buyerToken`
6. Apifox 环境变量：

```text
baseUrl = http://localhost:8080
businessDate = 2026-08-01
```

`businessDate` 应改为实际测试日期。Token Header：

```text
Authorization: Bearer {{operatorToken}}
```

或：

```text
Authorization: Bearer {{buyerToken}}
```

---

## 2. 手工生成库存风险快照

采购管理员调用：

```http
POST {{baseUrl}}/api/scheduled-jobs/inventory-risk/run?businessDate={{businessDate}}
```

Header：

```text
Authorization: Bearer {{buyerToken}}
```

Body：`none`

预期：

```text
HTTP 200
code = 0
data.jobName = DAILY_INVENTORY_RISK_SCAN
data.businessDate = businessDate
data.status = SUCCESS 或 PARTIAL_SUCCESS
data.totalCount > 0
data.successCount > 0
```

数据库检查：

```sql
SELECT snapshot_date, risk_type, severity, COUNT(*)
FROM inventory_risk_snapshot
WHERE snapshot_date = '2026-08-01'
GROUP BY snapshot_date, risk_type, severity;
```

若存在 `STOCKOUT` 或 `LOW_STOCK`，运营人员会异步收到 `inventory.risk_detected` 消息。

### 幂等验证

再次调用完全相同的地址。

预期：返回同一个任务日志 ID，数据不会重复插入。

```sql
SELECT COUNT(*)
FROM scheduled_job_log
WHERE job_name = 'DAILY_INVENTORY_RISK_SCAN'
  AND business_date = '2026-08-01';
```

预期为 `1`。

---

## 3. 经营驾驶舱

```http
GET {{baseUrl}}/api/dashboard/overview
```

Header 可使用任一角色 Token。

可选参数：

```text
storeId
trendDays：7～90，默认30
salesDays：7～30，默认14
supplierDays：30～365，默认90
```

推荐测试：

```http
GET {{baseUrl}}/api/dashboard/overview?trendDays=30&salesDays=14&supplierDays=90
```

预期结构：

```text
data.cards.highRiskProductCount
data.cards.overstockProductCount
data.cards.pendingPlanCount
data.cards.inTransitPurchaseQuantity
data.cards.inventoryTotalValue
data.cards.monthPurchaseAmount

data.storeRiskRanking
data.riskTrend
data.salesVsForecast
data.supplierPerformance
data.generatedAt
```

门店筛选：

```http
GET {{baseUrl}}/api/dashboard/overview?storeId=1
```

非法参数：

```http
GET {{baseUrl}}/api/dashboard/overview?trendDays=2
```

预期 HTTP 400。

---

## 4. 手工生成需求预测

> 当前测试数据约为 8 家门店 × 120 个商品 × 2 个预测周期 × 2 种算法，即约 3840 个组合。该接口可能耗时较长，不要重复点击。

```http
POST {{baseUrl}}/api/scheduled-jobs/demand-forecast/run?businessDate={{businessDate}}
```

Header：

```text
Authorization: Bearer {{buyerToken}}
```

Body：`none`

预期：

```text
data.jobName = DAILY_DEMAND_FORECAST
data.status = SUCCESS 或 PARTIAL_SUCCESS
data.totalCount > 0
data.successCount + data.failureCount = data.totalCount
```

成功完成后，运营人员异步收到：

```text
eventType = forecast.completed
```

数据库检查：

```sql
SELECT forecast_date, horizon_days, method, COUNT(*)
FROM demand_forecast
WHERE forecast_date = DATE_ADD('2026-08-01', INTERVAL 1 DAY)
GROUP BY forecast_date, horizon_days, method;
```

再次调用相同业务日期时，应直接返回原成功日志，不重复执行。

---

## 5. 手工回填实际销量并计算预测误差

该任务只处理已经到期且尚未评估的预测。

```http
POST {{baseUrl}}/api/scheduled-jobs/forecast-evaluation/run?businessDate={{businessDate}}
```

Header：

```text
Authorization: Bearer {{buyerToken}}
```

预期：

```text
data.jobName = DAILY_FORECAST_EVALUATION
data.status = SUCCESS 或 PARTIAL_SUCCESS
```

当当前日期没有到期预测时：

```text
totalCount = 0
successCount = 0
failureCount = 0
status = SUCCESS
```

这是正常结果。

---

## 6. 查询定时任务日志

```http
GET {{baseUrl}}/api/scheduled-jobs?page=1&size=20
```

可选筛选：

```http
GET {{baseUrl}}/api/scheduled-jobs?jobName=DAILY_INVENTORY_RISK_SCAN&status=SUCCESS&startDate=2026-08-01&endDate=2026-08-01
```

仅 `PURCHASER` 可访问。

使用 `operatorToken` 调用，预期 HTTP 403。

---

## 7. 生成 plan.submitted 消息

### 7.1 运营人员创建补货草稿

```http
POST {{baseUrl}}/api/replenishment-plans
```

Header：

```text
Authorization: Bearer {{operatorToken}}
Content-Type: application/json
```

Body 示例：

```json
{
  "storeId": 1,
  "remark": "阶段六消息通知测试",
  "items": [
    {
      "productId": 1,
      "requestedQuantity": 60,
      "reason": "阶段六待审批消息测试"
    }
  ]
}
```

记录：

```text
planId = data.plan.id
```

数量应以当前库存风险接口返回的合法整箱/MOQ数量为准。

### 7.2 提交审批

```http
POST {{baseUrl}}/api/replenishment-plans/{{planId}}/submit
```

Header：

```text
Authorization: Bearer {{operatorToken}}
```

Body：`none`

业务接口成功后稍等并刷新消息。

### 7.3 buyer01 查询消息

```http
GET {{baseUrl}}/api/notifications?unreadOnly=true&eventType=plan.submitted&page=1&size=20
```

Header：

```text
Authorization: Bearer {{buyerToken}}
```

预期：

```text
data.records[0].eventType = plan.submitted
data.records[0].level = WARNING
data.records[0].businessType = REPLENISHMENT_PLAN
data.records[0].businessId = planId
data.records[0].readFlag = false
```

记录：

```text
notificationId = data.records[0].id
```

---

## 8. 未读数、单条已读和全部已读

### 8.1 未读数

```http
GET {{baseUrl}}/api/notifications/unread-count
```

Header 使用 `buyerToken`。

预期：

```text
data.unreadCount >= 1
```

### 8.2 单条已读

```http
POST {{baseUrl}}/api/notifications/{{notificationId}}/read
```

Header 使用 `buyerToken`，Body 为 `none`。

预期：

```text
data.readFlag = true
data.readAt 不为空
```

重复调用同一地址仍成功，不重复修改其他消息。

### 8.3 全部已读

```http
POST {{baseUrl}}/api/notifications/read-all
```

预期：

```text
data.updatedCount >= 0
```

再次查询未读数，预期为 `0`。

### 8.4 用户隔离

用 `operatorToken` 访问 buyer01 的 `notificationId`：

```http
POST {{baseUrl}}/api/notifications/{{notificationId}}/read
```

预期 HTTP 404，且 buyer01 消息归属不变。

---

## 9. 审批结果消息

### 9.1 审批通过

```http
POST {{baseUrl}}/api/replenishment-plans/{{planId}}/approve
```

Header：

```text
Authorization: Bearer {{buyerToken}}
Content-Type: application/json
```

Body：

```json
{
  "opinion": "阶段六消息测试，同意"
}
```

随后使用 `operatorToken` 查询：

```http
GET {{baseUrl}}/api/notifications?eventType=plan.approved&page=1&size=20
```

预期：

```text
eventType = plan.approved
level = SUCCESS
businessId = planId
```

### 9.2 驳回分支

另建一张新计划并提交，再调用：

```http
POST {{baseUrl}}/api/replenishment-plans/{{anotherPlanId}}/reject
```

Body：

```json
{
  "opinion": "阶段六驳回消息测试"
}
```

operator01 应收到：

```text
eventType = plan.rejected
level = ERROR
```

---

## 10. 采购发货和到货消息

使用一张新的 `APPROVED` 补货计划，按阶段四流程：

```text
生成采购单
→ confirm
→ ship
→ receive
```

采购发货后，补货计划创建人查询：

```http
GET {{baseUrl}}/api/notifications?eventType=purchase.shipped
```

预期：

```text
eventType = purchase.shipped
businessType = PURCHASE_ORDER
level = INFO
```

部分或全部到货后查询：

```http
GET {{baseUrl}}/api/notifications?eventType=purchase.received
```

每一笔有效入库会生成一条独立事件，内容包含本次到货数量。

重复调用 `ship` 或使用同一入库幂等号，不应新增重复业务操作或重复消息。

---

## 11. SSE 实时推送

在 Apifox 新建并保持以下请求：

```http
GET {{baseUrl}}/api/notifications/stream
```

Header 使用需要接收消息的用户 Token。

预期首先收到：

```text
event: connected
```

之后约每 25 秒收到：

```text
event: heartbeat
```

保持该请求不关闭，在另一个 Apifox 标签触发该用户对应的新业务事件。

预期实时收到：

```text
event: notification
id: 消息ID
data: 消息对象
```

SSE 请求持续处于等待状态是正常现象。

---

## 12. RabbitMQ Outbox 可靠性

### 12.1 正常事件

触发一次提交、审批、发货或入库后执行：

```sql
SELECT event_id, event_type, status, retry_count, error_message, published_at
FROM business_event_outbox
ORDER BY id DESC
LIMIT 20;
```

正常预期：

```text
status = PUBLISHED
published_at 不为空
```

### 12.2 RabbitMQ 临时不可用

1. 临时停止 RabbitMQ 容器。
2. 提交一张新的补货计划。
3. 补货计划业务本身仍应成功。
4. 查询 Outbox，应看到 `PENDING` 或 `FAILED`，并记录重试信息。
5. 恢复 RabbitMQ。
6. 等待约 60 秒。
7. Outbox 应转为 `PUBLISHED`，对应用户收到消息。

这项测试会影响公共 RabbitMQ，请确保没有其他人在同时使用后再进行。

---

## 13. 重复消费幂等与死信

自动化测试覆盖：

```text
NotificationServiceTest
NotificationRetryPolicyTest
```

数据库层保证：

```text
UNIQUE (user_id, event_id)
```

同一事件重复投递时，`notification` 只保留一条，并且不会重复 SSE 推送。

最终消费失败记录：

```sql
SELECT *
FROM business_event_failure_log
ORDER BY id DESC;
```

RabbitMQ 管理页面中最终失败消息进入：

```text
retailmind.notification.dlq
```

正常业务验收不要求故意破坏 notification 表来制造死信。

---

## 14. 数据库综合核对

```sql
SELECT status, COUNT(*)
FROM business_event_outbox
GROUP BY status;

SELECT user_id, event_type, read_flag, COUNT(*)
FROM notification
GROUP BY user_id, event_type, read_flag
ORDER BY user_id, event_type;

SELECT job_name, business_date, status, total_count, success_count, failure_count
FROM scheduled_job_log
ORDER BY id DESC;

SELECT snapshot_date, risk_type, COUNT(*)
FROM inventory_risk_snapshot
GROUP BY snapshot_date, risk_type
ORDER BY snapshot_date DESC, risk_type;
```

---

## 15. 原业务回归

阶段六验收后至少回归：

1. 登录、`/api/auth/me` 和退出黑名单。
2. 库存风险列表与详情。
3. 需求预测预览和保存。
4. 决策方案生成。
5. 调拨审批、发货和收货。
6. 补货计划提交、通过和驳回。
7. 采购确认、发货、部分到货和完成入库。
8. 库存流水与效果复盘。
9. OPERATOR 调用采购或手工任务接口返回 HTTP 403。
10. RabbitMQ 不可用时普通查询功能仍可使用。
