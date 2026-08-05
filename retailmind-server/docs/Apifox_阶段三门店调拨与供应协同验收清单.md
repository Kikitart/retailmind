# RetailMind 阶段三：门店调拨与供应协同中心 Apifox 验收清单

## 1. 前置条件

1. 阶段一、阶段二已验收通过。
2. 执行 `database/migration/V20260731_03__phase3_store_transfer.sql`。
3. 后端正常启动。
4. 准备 `operator01` 与 `buyer01` 两个 Token；采购角色编码为 `PURCHASER`。
5. 先使用库存风险接口找到一个 `STOCKOUT` 或 `LOW_STOCK` 的目标门店商品，再确认其他门店存在 `NORMAL`、`OVERSTOCK` 或 `NO_SALES` 库存。

统一 Header：

```text
Authorization: Bearer <accessToken>
Content-Type: application/json
```

---

## 2. 查询真实调拨建议

```http
GET /api/transfer-suggestions?targetStoreId=1&productId=1&requestedQuantity=40&horizonDays=7&forecastMethod=MOVING_AVERAGE
```

检查：

- `requestedQuantity` 不超过 `targetShortageQuantity`。
- `allocatedQuantity + unmetQuantity = requestedQuantity`。
- 每个来源的 `allocatedQuantity` 是 `packSize` 整数倍。
- 来源风险只能是 `OVERSTOCK`、`NO_SALES`、`NORMAL`。
- 不出现 `STOCKOUT`、`LOW_STOCK` 来源。
- 同城来源排在跨城来源前。
- 相同城市条件下，积压/无销量来源优先。
- `sourceCurrentQuantitySnapshot - sourceReservedQuantitySnapshot - sourceProtectedQuantity >= allocatedQuantity`。
- `allocationReason` 能解释同城、风险类型、保护量和分配量。

非法检查：

- `requestedQuantity<=0`：参数失败。
- 请求量超过目标缺口：业务失败。
- 目标商品没有补货缺口：业务失败。

---

## 3. 生成调拨优先决策方案

```http
POST /api/decision-schemes/generate
```

```json
{
  "storeId": 1,
  "categoryId": 1,
  "forecastHorizonDays": 7,
  "forecastMethod": "MOVING_AVERAGE",
  "budgetLimit": 5000.00,
  "preferTransfer": true,
  "onlyHighRisk": false,
  "remark": "阶段三调拨优先混合履约方案"
}
```

检查：

- `scheme.fulfillmentMode=TRANSFER_FIRST_PURCHASE_FALLBACK`。
- `decisionNote` 不再写“阶段三再实现”，而是说明已真实计算调拨。
- 明细返回 `transferQuantity`、`purchaseQuantity`、`unmetQuantity`。
- `allocatedQuantity = transferQuantity + purchaseQuantity`。
- `allocatedAmount = purchaseQuantity × unitPurchasePrice`，调拨量不占预算。
- `fulfillmentType` 为 `TRANSFER`、`PURCHASE` 或 `MIXED`。
- 有调拨的明细返回 `transferAllocations`。
- `generationSnapshot` 中有调拨和采购汇总。

保存：

```text
schemeId = data.scheme.id
itemId = data.items[0].id
```

---

## 4. 关闭调拨生成纯采购方案

将 `preferTransfer=false` 再生成一张方案。

检查：

- `fulfillmentMode=PURCHASE_ONLY`。
- 所有明细 `transferQuantity=0`。
- `purchaseQuantity=allocatedQuantity`。
- 阶段二预算、MOQ、整箱规则保持不变。

---

## 5. 人工调整混合履约明细

```http
PUT /api/decision-schemes/{schemeId}/items/{itemId}
```

```json
{
  "allocatedQuantity": 60,
  "reason": "保留调拨量，缩减采购量"
}
```

检查：

- 请求中的数量表示调拨+采购总量。
- 不能小于已经确定的 `transferQuantity`。
- 调拨分配不被静默修改。
- 实际只调整 `purchaseQuantity`。
- 新采购量仍满足 MOQ 和整箱。
- 调整后采购金额不超过预算。

---

## 6. 完整转换为执行草稿

```http
POST /api/decision-schemes/{schemeId}/convert-to-execution-drafts
```

检查：

- 返回 `replenishmentPlan`，没有采购数量时允许为 `null`。
- 返回一个或多个 `transferOrders`。
- 同一调出门店的商品合并到一张调拨单。
- 调拨单 `status=DRAFT`。
- 补货计划 `sourceType=DECISION`、`status=DRAFT`。
- 补货计划仅包含 `purchaseQuantity>0` 的商品。
- 调拨单仅包含对应来源门店的分配数量。
- `decision_scheme.status=CONVERTED`。
- `convertedTransferOrderCount` 与返回调拨单数量一致。

再次调用同一接口：

- 返回相同补货计划 ID。
- 返回相同调拨单 ID 集合。
- 数据库不新增重复草稿。

---

## 7. 旧转换接口兼容

对含调拨量的方案调用：

```http
POST /api/decision-schemes/{schemeId}/convert-to-replenishment-draft
```

预期：提示使用 `convert-to-execution-drafts`，不能只生成采购草稿而遗漏调拨。

对 `preferTransfer=false` 的纯采购方案调用旧接口，仍应正常生成补货草稿。

---

## 8. 手工创建调拨草稿

```http
POST /api/transfer-orders
```

```json
{
  "sourceStoreId": 2,
  "targetStoreId": 1,
  "items": [
    {
      "productId": 1,
      "requestedQuantity": 20
    }
  ],
  "remark": "手工调拨测试"
}
```

检查：

- 仅 OPERATOR 可创建。
- 调出、调入门店不能相同。
- 同一单不能重复商品。
- 数量必须大于0并符合整箱。
- 数量不能超过目标缺口和来源安全可调拨量。
- 手工请求传入 `decisionSchemeId` 会被拒绝。
- 返回 `status=DRAFT` 和 `CREATE` 操作日志。

保存：

```text
orderId = data.order.id
```

---

## 9. 查询调拨列表和详情

```http
GET /api/transfer-orders?page=1&size=20&status=DRAFT
GET /api/transfer-orders/{orderId}
```

检查：

- OPERATOR 只能看自己创建的调拨单。
- PURCHASER 可查看全部。
- 支持来源门店、目标门店、创建人、状态、日期和关键词筛选。
- 详情返回商品快照和完整 `actionLogs`。

---

## 10. 提交调拨审批

```http
POST /api/transfer-orders/{orderId}/submit
```

检查：

- 仅创建人 OPERATOR 可提交。
- `DRAFT → PENDING`。
- 重复提交被拦截。
- 新增 `SUBMIT` 日志。

---

## 11. 审批驳回分支

使用另一张 PENDING 调拨单：

```http
POST /api/transfer-orders/{orderId}/reject
```

```json
{
  "comment": "来源门店近期活动，暂不调出"
}
```

检查：

- 仅 PURCHASER 可操作。
- `PENDING → REJECTED`。
- 审批意见和审批人写入。
- 不修改库存。

---

## 12. 审批通过与库存预留

记录审批前来源库存：

```sql
SELECT current_quantity, in_transit_quantity, reserved_quantity
FROM inventory
WHERE store_id=<sourceStoreId> AND product_id=<productId>;
```

请求：

```http
POST /api/transfer-orders/{orderId}/approve
```

```json
{
  "comment": "库存充足，同意调拨"
}
```

检查：

- `PENDING → APPROVED`。
- 来源 `reserved_quantity` 增加调拨量。
- 来源 `current_quantity` 暂时不变。
- 目标库存暂时不变。
- 审批时重新校验来源保护线和目标剩余缺口。
- 两张调拨单竞争同一目标缺口时，后审批者不能造成超量调拨。
- 重复审批被拦截且不会重复预留。

---

## 13. 确认发货

```http
POST /api/transfer-orders/{orderId}/ship
```

```json
{
  "comment": "门店已完成出库"
}
```

检查：

- `APPROVED → IN_TRANSIT`。
- 来源 `current_quantity` 减少调拨量。
- 来源 `reserved_quantity` 减少调拨量。
- 目标 `in_transit_quantity` 增加调拨量。
- 明细 `shippedQuantity` 更新。
- 重复发货被拦截，不重复扣库存。

---

## 14. 确认收货

```http
POST /api/transfer-orders/{orderId}/receive
```

```json
{
  "comment": "调入门店已验收入库"
}
```

检查：

- `IN_TRANSIT → COMPLETED`。
- 目标 `in_transit_quantity` 减少调拨量。
- 目标 `current_quantity` 增加调拨量。
- 明细 `receivedQuantity` 更新。
- 重复收货被拦截，不重复入库。

---

## 15. 取消调拨

新建草稿或待审批调拨单：

```http
POST /api/transfer-orders/{orderId}/cancel
```

```json
{
  "comment": "需求已变化"
}
```

检查：

- 仅创建人 OPERATOR 可取消。
- 仅 `DRAFT`、`PENDING` 可取消。
- 状态变为 `CANCELLED`。
- APPROVED、IN_TRANSIT、COMPLETED 不允许取消。

---

## 16. 权限矩阵

| 操作 | OPERATOR | PURCHASER |
|---|---:|---:|
| 查询调拨建议 | 允许 | 允许 |
| 查询自己的调拨单 | 允许 | 允许 |
| 查询其他人的调拨单 | 禁止 | 允许 |
| 创建调拨草稿 | 允许 | 禁止 |
| 提交、取消 | 仅本人 | 禁止 |
| 审批通过、驳回 | 禁止 | 允许 |
| 发货、收货 | 禁止 | 允许 |
| 转换自己决策方案 | 允许 | 禁止 |

---

## 17. 原功能回归

必须继续通过：

1. 原登录和 JWT 鉴权；
2. `/api/inventory-risks` 原路径与旧字段；
3. 阶段一两种预测算法与风险类型；
4. 阶段二纯采购决策方案和预算分配；
5. 手工补货草稿创建、修改、删除；
6. 补货提交、通过、驳回；
7. 原固定演示商品补货数量；
8. Agent 不可用时普通业务不受影响。
