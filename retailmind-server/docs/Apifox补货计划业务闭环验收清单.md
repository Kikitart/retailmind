# RetailMind 补货计划业务闭环验收清单

数据库现有状态使用 `PENDING` 表示“待审批”，不是 `SUBMITTED`。

所有请求都需要携带：

```text
Authorization: Bearer <accessToken>
```

## 一、先查询现有演示计划

运营或采购账号均可访问：

```http
GET http://localhost:8080/api/replenishment-plans?page=1&size=20
```

筛选待审批：

```http
GET http://localhost:8080/api/replenishment-plans?status=PENDING&page=1&size=20
```

查看现有计划详情：

```http
GET http://localhost:8080/api/replenishment-plans/1
```

---

## 二、运营人员创建补货草稿

登录：

```json
{
  "username": "operator01",
  "password": "password"
}
```

创建：

```http
POST http://localhost:8080/api/replenishment-plans
Content-Type: application/json
```

请求体：

```json
{
  "storeId": 1,
  "remark": "上海徐汇店饮料补货测试",
  "items": [
    {
      "productId": 1,
      "requestedQuantity": 60,
      "reason": "高风险商品，按整箱补货"
    },
    {
      "productId": 2,
      "requestedQuantity": 40,
      "reason": "满足最小起订量"
    }
  ]
}
```

预期：

- `code = 0`
- `status = DRAFT`
- `sourceType = MANUAL`
- 返回新的计划ID和计划编号
- 总商品数为2
- 总数量为100

记录返回的：

```text
data.plan.id
```

后续用 `<planId>` 表示。

---

## 三、验证数量规则

以下数量不符合每箱20件规则：

```json
{
  "storeId": 1,
  "remark": "错误数量测试",
  "items": [
    {
      "productId": 1,
      "requestedQuantity": 50
    }
  ]
}
```

预期返回HTTP 400，并提示必须是每箱数量的整数倍。

---

## 四、修改草稿

```http
PUT http://localhost:8080/api/replenishment-plans/<planId>
Content-Type: application/json
```

```json
{
  "remark": "修改后的补货草稿",
  "items": [
    {
      "productId": 1,
      "requestedQuantity": 80,
      "reason": "运营人员调整为4箱"
    },
    {
      "productId": 2,
      "requestedQuantity": 40
    }
  ]
}
```

预期计划仍为 `DRAFT`，总数量变为120。

---

## 五、提交审批

```http
POST http://localhost:8080/api/replenishment-plans/<planId>/submit
```

不需要请求体。

预期：

- 状态由 `DRAFT` 变为 `PENDING`
- `submittedAt` 有值
- 审批记录新增 `SUBMIT`

提交后再次修改，预期返回HTTP 409。

---

## 六、采购管理员审批通过

重新使用采购账号登录：

```json
{
  "username": "buyer01",
  "password": "password"
}
```

通过：

```http
POST http://localhost:8080/api/replenishment-plans/<planId>/approve
Content-Type: application/json
```

```json
{
  "opinion": "数量和供应规则合理，同意补货"
}
```

预期：

- 状态变为 `APPROVED`
- `completedAt` 有值
- 所有明细 `approvedQuantity = requestedQuantity`
- 审批记录新增 `APPROVE`

再次审批同一计划，预期返回HTTP 409。

---

## 七、驳回流程

再由运营人员创建并提交一张新计划，然后采购人员请求：

```http
POST http://localhost:8080/api/replenishment-plans/<newPlanId>/reject
Content-Type: application/json
```

```json
{
  "opinion": "在途库存尚未核实，请重新调整"
}
```

预期：

- 状态变为 `REJECTED`
- 所有明细 `approvedQuantity = 0`
- 审批记录新增 `REJECT`

---

## 八、删除草稿

只有创建人可以删除自己的 `DRAFT`：

```http
DELETE http://localhost:8080/api/replenishment-plans/<draftPlanId>
```

预期成功。

删除 `PENDING`、`APPROVED` 或 `REJECTED` 计划，预期返回HTTP 409。

---

## 九、角色权限

运营账号：

- 查询：允许
- 创建、修改、删除、提交：允许
- 通过、驳回：HTTP 403

采购账号：

- 查询：允许
- 通过、驳回：允许
- 创建、修改、删除、提交：HTTP 403

---

## 十、数据库核对

```sql
SELECT
    id,
    plan_no,
    status,
    total_items,
    total_quantity,
    estimated_amount,
    submitted_at,
    completed_at
FROM replenishment_plan
ORDER BY created_at DESC;

SELECT *
FROM replenishment_item
ORDER BY created_at DESC;

SELECT *
FROM approval_record
ORDER BY created_at DESC;
```
