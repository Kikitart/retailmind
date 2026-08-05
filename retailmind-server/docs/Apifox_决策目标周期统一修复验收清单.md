# RetailMind 决策目标周期统一修复验收清单

## 1. 前置条件

- 已覆盖本修复包并重启后端。
- 无需执行数据库 SQL。
- 使用 `operator01` Token 查询风险并生成方案。

## 2. 风险与建议数量一致性

请求：

```http
GET /api/inventory-risks/{storeId}/{productId}?horizonDays=7&forecastMethod=MOVING_AVERAGE
```

以“上海浦东店-高钙牛奶250ml”为例，当前可用库存48、7天预测需求52、整箱6、MOQ 6时，预期：

- `forecastHorizonDays = 7`
- `forecastDemand = 52`
- `targetStockDays = 7`
- `rawReplenishmentQuantity = 4`
- `finalReplenishmentQuantity = 6`
- 计算步骤出现：`方案目标库存天数 = max(预测周期7天, 交货周期4天 + 安全库存2天 = 6天) = 7天`

## 3. 7天方案完整覆盖7天缺口

重新生成一张新方案：

```http
POST /api/decision-schemes/generate
```

示例参数：

```json
{
  "storeId": 2,
  "budgetLimit": 5000,
  "forecastHorizonDays": 7,
  "forecastMethod": "MOVING_AVERAGE",
  "preferTransfer": true,
  "onlyHighRisk": true,
  "remark": "7天目标周期统一修复验收"
}
```

针对调拨前库存24、7天预测需求52、整箱6、MOQ 6的商品，预期：

- `suggestedQuantity = 30`
- 若安全调拨量为24，则 `transferQuantity = 24`
- 预算和供应规则允许时 `purchaseQuantity = 6`
- `unmetQuantity = 0`
- 若预算不足，则 `unmetQuantity > 0`，不能错误显示完全满足

## 4. 期末库存等于0的边界

对于预测周期结束时库存刚好为0的商品：

- 不应仅因 `expectedStockAtHorizon = 0` 判定为 `STOCKOUT`
- 仍需结合交货周期和安全库存判断 `NORMAL` 或 `LOW_STOCK`

## 5. 回归检查

- 14天方案使用完整14天预测需求。
- 当 `交货周期 + 安全库存天数` 大于预测周期时，仍使用更长的业务保护周期。
- 调出门店保护量同样按 `max(预测周期, 交货周期+安全库存)` 计算。
- 原有MOQ、整箱、预算、调拨优先和采购兜底规则保持不变。
