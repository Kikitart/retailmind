# RetailMind 阶段二：智能决策工作台 Apifox 验收清单

## 1. 前置条件

1. 阶段一覆盖和数据库迁移已完成。
2. 执行 `database/migration/V20260730_02__phase2_decision_scheme.sql`。
3. 后端正常启动，`GET /actuator/health` 中数据库、Redis、RabbitMQ 均为 `UP`。
4. 准备两个 Token：
   - `operator01`：运营人员；
   - `buyer01`：采购管理员，正式角色编码仍为 `PURCHASER`。
5. Header：

```text
Authorization: Bearer <accessToken>
Content-Type: application/json
```

> 下文示例沿用门店 1、商品分类 1。数据库如果重新初始化，应先用 `/api/stores` 和 `/api/product-categories` 确认实际 ID。

---

## 2. 生成 5000 元高风险饮料方案

### 请求

```http
POST /api/decision-schemes/generate
```

```json
{
  "storeId": 1,
  "categoryId": 1,
  "riskType": "STOCKOUT",
  "forecastHorizonDays": 7,
  "forecastMethod": "MOVING_AVERAGE",
  "budgetLimit": 5000.00,
  "preferTransfer": true,
  "onlyHighRisk": true,
  "remark": "徐汇店未来7天高风险饮料方案"
}
```

### 检查

- HTTP 200，统一响应 `code=0`。
- `scheme.status=DRAFT`。
- `scheme.budgetLimit=5000.00`。
- `scheme.allocatedAmount <= 5000.00`。
- `remainingBudget = budgetLimit - allocatedAmount`。
- `fulfillmentMode=PURCHASE_ONLY`。
- `preferTransfer=true` 被保存。
- `decisionNote` 明确说明真实调拨将在阶段三接入。
- `items` 按 `priorityRank` 从小到大返回。
- 每个明细包含风险、预测、MOQ、整箱、价格、分配数量和解释。
- `unmetItems` 只包含 `unmetQuantity > 0` 的商品。
- `generationSnapshot` 和 `calcSnapshot` 为可解析 JSON。

保存返回的：

```text
schemeId = data.scheme.id
itemId = data.items[0].id
```

---

## 3. 验证默认同时处理两类风险

### 请求

```http
POST /api/decision-schemes/generate
```

```json
{
  "storeId": 1,
  "categoryId": 1,
  "forecastHorizonDays": 7,
  "forecastMethod": "WEIGHTED_MOVING_AVERAGE",
  "budgetLimit": 5000.00,
  "preferTransfer": false,
  "onlyHighRisk": false
}
```

### 检查

- 不传 `riskType` 时只纳入 `STOCKOUT`、`LOW_STOCK`。
- 不应纳入 `NORMAL`、`OVERSTOCK`、`NO_SALES`。
- 相同风险类型和严重程度下，可售天数更短者优先。
- 可售天数相同后，预测日均销量更高者优先。

---

## 4. 预算充足与预算不足

分别使用较大预算和较小预算生成方案。

### 预算充足预期

- 所有明细 `allocationStatus=FULL`。
- `allocatedQuantity=suggestedQuantity`。
- `unmetItems=0`。

### 预算不足预期

- 总金额始终不超过预算。
- 可能出现 `PARTIAL` 或 `UNFUNDED`。
- `PARTIAL` 的数量仍满足 MOQ 和整箱。
- `UNFUNDED` 的 `allocatedQuantity=0`。
- `allocationReason` 说明剩余预算和最小可执行数量。

---

## 5. 查询方案列表

```http
GET /api/decision-schemes?page=1&size=20&status=DRAFT&storeId=1
```

### 检查

- OPERATOR 只能看到自己创建的方案。
- 支持方案号、备注、门店名、创建人关键词。
- `statusName`、`forecastMethodName`、`riskTypeName` 返回中文名称。
- 列表不需要返回较大的生成快照。

采购管理员测试：

```http
GET /api/decision-schemes?page=1&size=20&createdBy=<operator用户ID>
```

PURCHASER 应能查询指定创建人的方案。

---

## 6. 查询方案详情

```http
GET /api/decision-schemes/{schemeId}
```

### 检查

- 创建该方案的 OPERATOR 返回200。
- 其他 OPERATOR 返回403。
- PURCHASER 返回200。
- `budgetAllocationRules` 返回确定性排序和预算规则。
- `items` 与数据库 `decision_scheme_item` 一致。

---

## 7. 调整商品数量

先从详情获取该商品的：

- `suggestedQuantity`
- `minOrderQty`
- `packSize`
- `unitPurchasePrice`

### 合法调整

```http
PUT /api/decision-schemes/{schemeId}/items/{itemId}
```

```json
{
  "allocatedQuantity": 40,
  "reason": "本周预算临时收紧"
}
```

检查：

- 数量、金额、未满足数量和状态更新。
- 方案级汇总同步更新。
- `allocationReason` 记录人工调整原因。

### 取消商品

```json
{
  "allocatedQuantity": 0,
  "reason": "本次暂不补货"
}
```

检查：

- `allocationStatus=UNFUNDED`。
- `allocatedAmount=0`。
- `unmetQuantity=suggestedQuantity`。

### 非法数量

依次验证：

- 小于0：参数校验失败；
- 大于 `suggestedQuantity`：业务失败；
- 小于整箱修正后的 MOQ：业务失败；
- 不是 `packSize` 整数倍：业务失败；
- 使总金额超过预算：业务失败。

---

## 8. 删除一个方案明细

```http
DELETE /api/decision-schemes/{schemeId}/items/{itemId}
```

### 检查

- 明细删除。
- `totalCandidates`、`selectedItems`、数量、金额和剩余预算重新汇总。
- 删除其他 OPERATOR 的方案明细返回403。

---

## 9. 重新计算

```http
POST /api/decision-schemes/{schemeId}/recalculate
```

### 检查

- 原明细被当前库存风险结果替换，不重复叠加。
- 使用原来的门店、分类、风险、预测方法、周期和预算。
- `generationSnapshot` 的 `generatedAt` 更新。
- 重新执行优先级和预算规则。

---

## 10. 一键转换为补货草稿

```http
POST /api/decision-schemes/{schemeId}/convert-to-replenishment-draft
```

### 检查

- 返回原补货计划详情结构。
- `plan.sourceType=DECISION`。
- `plan.status=DRAFT`。
- 只转换 `allocatedQuantity>0` 的商品。
- `requestedQuantity=allocatedQuantity`。
- `suggestedQuantity` 继续保留系统完整建议量。
- `calcSnapshot` 中保留风险、预测和分配依据。
- `decision_scheme.status=CONVERTED`。
- `convertedPlanId` 和 `convertedPlanNo` 已关联。

### 幂等检查

再次发送同一个请求：

- 返回同一个 `plan.id`、`plan.planNo`。
- `replenishment_plan` 不新增第二条记录。

---

## 11. 转换后状态机

对 `CONVERTED` 方案依次调用：

- 调整明细；
- 删除明细；
- 重新计算；
- 删除方案。

全部应被拦截，不允许修改已经转换的决策依据。

---

## 12. 删除草稿方案

新建一张未转换方案：

```http
DELETE /api/decision-schemes/{schemeId}
```

检查：

- 主表和明细删除。
- 只能删除自己创建的 `DRAFT`。
- 其他 OPERATOR 返回403。
- PURCHASER 没有写权限，返回403。

---

## 13. 角色权限

| 操作 | OPERATOR | PURCHASER |
|---|---:|---:|
| 查询自己的方案 | 允许 | 允许 |
| 查询其他运营人员方案 | 禁止 | 允许 |
| 生成方案 | 允许 | 禁止 |
| 调整/删除明细 | 仅本人草稿 | 禁止 |
| 重新计算 | 仅本人草稿 | 禁止 |
| 删除方案 | 仅本人草稿 | 禁止 |
| 转换补货草稿 | 仅本人草稿 | 禁止 |

---

## 14. 原业务回归

必须继续通过：

1. `/api/inventory-risks` 原路径与旧字段；
2. 阶段一 7/14 天预测和风险类型；
3. 徐汇店可乐建议60件；
4. 徐汇店橙汁建议40件；
5. `POST /api/replenishment-plans` 手工创建草稿；
6. 修改、删除、提交；
7. PURCHASER 通过或驳回；
8. 并发重复审批保护；
9. JWT、退出黑名单、401和403。

---

## 15. 数据库验收

```sql
SELECT COUNT(*) FROM decision_scheme;
SELECT COUNT(*) FROM decision_scheme_item;

SELECT
    id, scheme_no, budget_limit, allocated_amount,
    remaining_budget, status, converted_plan_id
FROM decision_scheme
ORDER BY id DESC
LIMIT 10;

SELECT
    scheme_id, priority_rank, product_id, risk_type, severity,
    suggested_quantity, allocated_quantity, unmet_quantity,
    allocation_status, allocated_amount
FROM decision_scheme_item
WHERE scheme_id = <schemeId>
ORDER BY priority_rank;
```

必须满足：

```text
allocated_amount <= budget_limit
remaining_budget = budget_limit - allocated_amount
```

转换后：

```sql
SELECT
    ds.scheme_no,
    ds.status AS scheme_status,
    rp.plan_no,
    rp.source_type,
    rp.status AS plan_status
FROM decision_scheme ds
JOIN replenishment_plan rp
    ON rp.id = ds.converted_plan_id
WHERE ds.id = <schemeId>;
```

预期：

```text
scheme_status = CONVERTED
source_type = DECISION
plan_status = DRAFT
```
