# RetailMind 基础数据与库存风险阶段验收清单

所有业务接口都需要携带登录后获得的请求头：

```text
Authorization: Bearer <accessToken>
```

运营人员和采购管理员均可访问本阶段接口。

## 1. 门店

```http
GET http://localhost:8080/api/stores
```

预期返回8家启用门店。

## 2. 商品分类

```http
GET http://localhost:8080/api/product-categories
```

预期返回8个启用分类。

## 3. 商品分页

```http
GET http://localhost:8080/api/products?page=1&size=20
```

预期：

- `code = 0`
- `data.total = 120`
- `data.records`最多20条

筛选示例：

```http
GET http://localhost:8080/api/products?page=1&size=20&categoryId=1&keyword=可乐
```

## 4. 库存风险列表

```http
GET http://localhost:8080/api/inventory-risks?page=1&size=20
```

支持：

- `storeId`
- `categoryId`
- `riskLevel=HIGH|MEDIUM|LOW|NO_SALES`
- `keyword`
- `page`
- `size`

高风险示例：

```http
GET http://localhost:8080/api/inventory-risks?riskLevel=HIGH&page=1&size=20
```

上海徐汇店饮料示例：

```http
GET http://localhost:8080/api/inventory-risks?storeId=1&categoryId=1&page=1&size=20
```

## 5. 固定风险详情

上海徐汇店 / 可乐500ml：

```http
GET http://localhost:8080/api/inventory-risks/1/1
```

重点检查：

- 风险等级应为 `HIGH`
- 原始补货量约为44件
- 最终补货量应为60件
- 返回完整计算步骤

上海徐汇店 / 橙汁1L：

```http
GET http://localhost:8080/api/inventory-risks/1/2
```

重点检查最终补货量应为40件。

杭州西湖店 / 矿泉水550ml：

```http
GET http://localhost:8080/api/inventory-risks/3/3
```

重点检查在途库存能够缓解风险。

## 6. 销量趋势

```http
GET http://localhost:8080/api/products/1/sales-trend?storeId=1&days=14
```

预期返回14个日期点、总销量、总销售额和日均销量。

## 7. 安全校验

不携带Token访问以上接口，应返回HTTP 401。

无效参数：

```http
GET http://localhost:8080/api/inventory-risks?riskLevel=UNKNOWN
```

应返回请求参数错误。

```http
GET http://localhost:8080/api/products?page=0
```

应返回HTTP 400。
