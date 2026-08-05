# RetailMind 阶段七：Agent 任务中心与受控业务工具网关 Apifox 验收清单

## 1. 前置条件

1. 阶段一至阶段六已经覆盖并验收。
2. 执行：

```text
database/migration/V20260801_07__phase7_agent_tool_gateway.sql
```

3. 后端正常启动。
4. 准备 `operatorToken` 和 `buyerToken`。
5. 找到一条真实库存风险记录，记录 `storeId`、`productId` 和 `finalReplenishmentQuantity`。

---

## 2. 查看七个工具定义

```http
GET http://localhost:8080/api/agent-tools/definitions
```

Header：

```text
Authorization: Bearer {{operatorToken}}
```

预期返回 7 个工具；`create_replenishment_draft` 应满足：

```text
category = WRITE
humanConfirmationRequired = true
allowedRoles = [OPERATOR]
```

---

## 3. 创建 Agent 任务

```http
POST http://localhost:8080/api/agent-tasks
```

Header：

```text
Authorization: Bearer {{operatorToken}}
Content-Type: application/json
```

Body：

```json
{
  "question": "分析华东一店可乐500ml的库存风险，并准备补货草稿",
  "intent": "REPLENISHMENT_PLAN",
  "context": {
    "storeId": 1,
    "productId": 1,
    "horizonDays": 7
  },
  "maxToolCalls": 12,
  "idempotencyKey": "PHASE7-TASK-001"
}
```

记录：

```text
data.task.id = taskId
```

预期：

```text
status = CREATED
toolCallCount = 0
threadId 不为空
steps[0].nodeName = task_created
```

重复发送相同 Body，应返回同一个 `taskId`。

---

## 4. 连接任务 SSE

```http
GET http://localhost:8080/api/agent-tasks/{{taskId}}/stream
```

Header：

```text
Authorization: Bearer {{operatorToken}}
Accept: text/event-stream
```

保持连接后调用下面的工具，应依次看到：

```text
tool_started
tool_succeeded
waiting_confirmation
```

---

## 5. 调用 query_inventory_risk

```http
POST http://localhost:8080/api/agent-tools/query-inventory-risk
```

Body：

```json
{
  "taskId": 1,
  "storeId": 1,
  "riskType": "STOCKOUT",
  "horizonDays": 7,
  "forecastMethod": "MOVING_AVERAGE",
  "page": 1,
  "size": 20
}
```

把 `taskId` 改为实际值。

预期：

```text
data.toolName = query_inventory_risk
data.success = true
data.callId 不为空
```

任务详情中的 `toolCallCount` 增加 1。

---

## 6. 调用 query_store_inventory

```http
POST http://localhost:8080/api/agent-tools/query-store-inventory
```

Body：

```json
{
  "taskId": 1,
  "storeId": 1,
  "productId": 1
}
```

检查：

```text
availableQuantity = currentQuantity + inTransitQuantity - reservedQuantity
```

---

## 7. 调用 query_product_sales

```http
POST http://localhost:8080/api/agent-tools/query-product-sales
```

Body：

```json
{
  "taskId": 1,
  "storeId": 1,
  "productId": 1
}
```

检查 7、14、30 天销量、环比和趋势均来自真实业务数据。

---

## 8. 调用 query_supplier_rule

```http
POST http://localhost:8080/api/agent-tools/query-supplier-rule
```

Body：

```json
{
  "taskId": 1,
  "productId": 1
}
```

预期返回：

```text
leadTimeDays
safetyStockDays
packSize
minOrderQty
purchasePrice
```

---

## 9. 调用 calculate_replenishment

```http
POST http://localhost:8080/api/agent-tools/calculate-replenishment
```

Body：

```json
{
  "taskId": 1,
  "storeId": 1,
  "productId": 1,
  "horizonDays": 7,
  "forecastMethod": "MOVING_AVERAGE"
}
```

预期 `suggestedQuantity` 与普通库存风险详情接口中的 `finalReplenishmentQuantity` 一致。

---

## 10. 准备写工具，但暂不执行

```http
POST http://localhost:8080/api/agent-tools/create-replenishment-draft/prepare
```

Header 必须使用 `operatorToken`。

Body：

```json
{
  "taskId": 1,
  "storeId": 1,
  "remark": "阶段七Agent人工确认补货草稿",
  "items": [
    {
      "productId": 1,
      "requestedQuantity": 60,
      "reason": "Java确定性规则计算后的补货建议"
    }
  ],
  "idempotencyKey": "PHASE7-DRAFT-001"
}
```

商品和数量要换成当前真实风险接口返回值，并满足整箱与 MOQ。

记录：

```text
data.confirmation.id = confirmationId
```

预期：

```text
confirmation.status = PENDING
Agent任务状态 = WAITING_CONFIRMATION
```

此时执行：

```sql
SELECT *
FROM replenishment_plan
WHERE source_type = 'AGENT'
  AND source_task_id = {{taskId}};
```

预期为空，证明 prepare 没有绕过人工确认写库。

---

## 11. 人工确认并执行 create_replenishment_draft

```http
POST http://localhost:8080/api/agent-tools/create-replenishment-draft/confirm/{{confirmationId}}
```

Header：

```text
Authorization: Bearer {{operatorToken}}
```

Body：`none`。

预期：

```text
data.toolName = create_replenishment_draft
data.data.plan.sourceType = AGENT
data.data.plan.status = DRAFT
Agent任务状态 = SUCCEEDED
confirmation.status = EXECUTED
```

记录：

```text
data.data.plan.id = planId
```

重复 confirm，应返回相同 `planId`，不能生成第二张补货计划。

---

## 12. 写工具拒绝分支

重新创建一个新任务和新的 PENDING confirmation，然后调用：

```http
POST http://localhost:8080/api/agent-tools/create-replenishment-draft/reject/{{confirmationId}}
```

Body：

```json
{
  "reason": "人工检查后决定暂不补货"
}
```

预期：

```text
confirmation.status = REJECTED
Agent任务状态 = CANCELLED
没有新增补货计划
```

---

## 13. 采购管理员禁止写工具

使用 `buyerToken` 调用 prepare：

```http
POST http://localhost:8080/api/agent-tools/create-replenishment-draft/prepare
```

发送合法 JSON，预期：

```text
HTTP 403
```

---

## 14. 任务所有权隔离

1. 使用 `operator01` 创建任务。
2. 使用另一个运营账号查询：

```http
GET /api/agent-tasks/{{taskId}}
```

预期 HTTP 403。

采购管理员可查看该任务，但不能绑定该任务执行工具。

---

## 15. 工具调用次数上限

创建：

```json
{
  "question": "工具次数上限测试",
  "maxToolCalls": 1,
  "idempotencyKey": "PHASE7-LIMIT-001"
}
```

第一次工具调用成功；第二次预期被拦截，错误信息包含：

```text
MAX_TOOL_CALLS_EXCEEDED
```

---

## 16. 查询任务详情和审计

```http
GET http://localhost:8080/api/agent-tasks/{{taskId}}
```

检查：

```text
steps：包含任务创建、工具开始/完成、人工确认
工具调用：包含工具名、参数、结果、耗时和状态
confirmations：包含PENDING/EXECUTED/REJECTED状态
```

数据库检查：

```sql
SELECT * FROM agent_task WHERE id = {{taskId}};
SELECT * FROM agent_step_log WHERE task_id = {{taskId}} ORDER BY step_no;
SELECT * FROM agent_tool_call_log WHERE task_id = {{taskId}} ORDER BY id;
SELECT * FROM agent_write_confirmation WHERE task_id = {{taskId}} ORDER BY id;
```

---

## 17. 原补货状态机回归

Agent 只创建 `DRAFT`，后续仍必须：

```text
operator submit
→ PENDING
→ buyer approve/reject
```

不得由 Agent 直接生成 APPROVED 计划，也不得直接生成采购单或修改库存。
