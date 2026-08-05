# RetailMind 阶段一：需求预测与库存风险中心升级 Apifox 验收清单

所有接口均需先登录，并携带：

```text
Authorization: Bearer <accessToken>
```

运营人员 `OPERATOR` 和采购管理员 `PURCHASER` 均可访问本阶段查询、计算和评估接口。

## 0. 前置检查

先执行数据库增量 SQL：

```text
database/migration/V20260730_01__phase1_demand_forecast.sql
```

检查：

```sql
SHOW TABLES LIKE 'demand_forecast';
SHOW TABLES LIKE 'forecast_evaluation';
```

两张表均应存在。

## 1. 销量统计

```http
GET http://localhost:8080/api/sales/statistics/1/1
```

重点检查：

- `code = 0`
- 返回 `salesLast7Days`、`salesPrevious7Days`、`salesLast14Days`、`salesLast30Days`
- 返回三种日均销量
- 返回 `weekOverWeekGrowthRate`
- `trendDirection` 为 `RISING|STABLE|FALLING|NO_SALES`
- `weekdayPattern` 固定7项
- `recent30DayTrend` 日期连续，缺失日期以0补齐

## 2. 移动平均预测预览

预测日期不传时默认明天；预测预览不写数据库，`persisted=false`。

```http
GET http://localhost:8080/api/demand-forecasts/1/1?horizonDays=7&method=MOVING_AVERAGE
```

重点检查：

- `method = MOVING_AVERAGE`
- `horizonDays = 7`
- `historyDays <= 14`
- `forecastQuantity >= 0`
- 有可读的 `calculationDescription`
- `persisted = false`

## 3. 加权移动平均预测预览

```http
GET http://localhost:8080/api/demand-forecasts/1/1?horizonDays=7&method=WEIGHTED_MOVING_AVERAGE
```

近期销量上升时，加权移动平均通常高于普通移动平均；下降时通常更低。
两者相同也可能是正常结果，取决于真实销量序列。

## 4. 两种预测算法对比

```http
GET http://localhost:8080/api/demand-forecasts/1/1/comparison?horizonDays=7
```

重点检查：

- 同时返回 `movingAverage` 和 `weightedMovingAverage`
- 返回 `quantityDifference`
- 普通移动平均预测量不为0时返回 `differenceRate`

## 5. 保存预测结果

```http
POST http://localhost:8080/api/demand-forecasts/calculate
Content-Type: application/json
```

```json
{
  "storeId": 1,
  "productId": 1,
  "horizonDays": 7,
  "method": "MOVING_AVERAGE"
}
```

预期：

- `persisted = true`
- 返回非空 `id`
- `demand_forecast` 新增一条记录
- 使用同样的门店、商品、日期、周期和方法再次请求时更新同一条记录，不重复插入

数据库核对：

```sql
SELECT *
FROM demand_forecast
WHERE store_id = 1 AND product_id = 1
ORDER BY id DESC;
```

## 6. 历史预测误差评估

先保存一条预测周期已经完整结束的历史预测，例如把 `forecastDate` 改成至少8天前：

```json
{
  "storeId": 1,
  "productId": 1,
  "forecastDate": "2026-07-01",
  "horizonDays": 7,
  "method": "MOVING_AVERAGE"
}
```

记录返回的 `<forecastId>`，然后：

```http
POST http://localhost:8080/api/demand-forecasts/<forecastId>/evaluate
```

预期：

- 返回预测量、实际量、绝对误差、百分比误差
- `forecast_evaluation` 保存一条记录
- 重复评估同一预测时更新原记录

尚未结束的预测调用评估接口，应返回 HTTP 400。

## 7. 升级后的库存风险列表

默认仍使用移动平均和7天预测：

```http
GET http://localhost:8080/api/inventory-risks?page=1&size=20
```

每条记录重点检查：

- 原字段 `riskLevel`、`finalReplenishmentQuantity` 仍存在
- 新字段 `riskType`、`severity`
- 7/14/30天销量和前7天销量
- `forecastMethod`、`forecastHorizonDays`、`forecastDemand`
- `expectedStockAtHorizon`
- `riskReason`、`suggestedAction`

汇总中应同时有原 `high/medium/low/noSales` 和新 `stockout/lowStock/normal/overstock`。

## 8. 查询未来7天可能缺货的饮料

上海徐汇店饮料：

```http
GET http://localhost:8080/api/inventory-risks?storeId=1&categoryId=1&riskType=STOCKOUT&horizonDays=7&forecastMethod=MOVING_AVERAGE&page=1&size=50
```

预期只返回 `riskType=STOCKOUT` 的商品，并按严重程度、风险类型和可售天数排序。

## 9. 查询积压商品

```http
GET http://localhost:8080/api/inventory-risks?riskType=OVERSTOCK&page=1&size=100
```

积压规则第一版为：

```text
可售天数 > max(30, 2 × (交货周期 + 安全库存天数))
```

无结果不代表接口错误，取决于当前测试数据是否存在达到阈值的商品。

## 10. 查询无销量商品

```http
GET http://localhost:8080/api/inventory-risks?riskType=NO_SALES&page=1&size=100
```

有库存但无销量时，严重程度为 `MEDIUM`，建议暂停补货并检查商品状态和库存清理方案。

## 11. 固定旧场景兼容

上海徐汇店 / 可乐500ml：

```http
GET http://localhost:8080/api/inventory-risks/1/1?horizonDays=7&forecastMethod=MOVING_AVERAGE
```

重点检查：

- 旧 `riskLevel` 仍存在
- 新 `riskType` 通常为 `STOCKOUT`
- 原始补货量约44件
- 最终建议补货量仍为60件
- 返回预测说明和完整计算步骤

上海徐汇店 / 橙汁1L：

```http
GET http://localhost:8080/api/inventory-risks/1/2?horizonDays=7&forecastMethod=MOVING_AVERAGE
```

重点检查最终建议补货量仍为40件。

## 12. 加权算法风险对比

```http
GET http://localhost:8080/api/inventory-risks/1/1?horizonDays=7&forecastMethod=WEIGHTED_MOVING_AVERAGE
```

与移动平均结果对比：

- `forecastDailyAverage`
- `forecastDemand`
- `riskType`
- `finalReplenishmentQuantity`

加权算法变化会影响预测和建议数量，这是用户显式选择后的正常行为。

## 13. 旧筛选继续兼容

```http
GET http://localhost:8080/api/inventory-risks?riskLevel=HIGH&page=1&size=20
```

应继续成功，不要求旧前端立即改为 `riskType`。

## 14. 非法参数

```http
GET http://localhost:8080/api/demand-forecasts/1/1?horizonDays=10
```

应返回 HTTP 400，提示仅支持7或14。

```http
GET http://localhost:8080/api/inventory-risks?riskType=UNKNOWN
```

应返回 HTTP 400。

```http
GET http://localhost:8080/api/inventory-risks?forecastMethod=UNKNOWN
```

应返回 HTTP 400。

## 15. 权限与原业务回归

- 不带 Token：HTTP 401
- `OPERATOR`：可查询和计算预测
- `PURCHASER`：可查询和计算预测
- 原补货草稿创建、修改、提交、审批、驳回流程仍需完整回归
- 新建补货明细的 `calcSnapshot` 应增加 `riskType`、`severity`、预测方法、预测量和7/14/30天销量
