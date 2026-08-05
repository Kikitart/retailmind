# RetailMind 阶段四：采购、发货与入库 Apifox 验收清单

## 1. 前置条件

1. 阶段一至阶段三已经覆盖并验收。
2. 执行 `database/migration/V20260731_04__phase4_purchase_execution.sql`。
3. 后端正常启动。
4. 准备 `operator01` 和 `buyer01` Token，正式采购角色为 `PURCHASER`。
5. 准备一张 `APPROVED` 补货计划，并记录 `planId`。

统一 Header：

```text
Authorization: Bearer <accessToken>
Content-Type: application/json
```

---

## 2. 从已审批补货计划生成采购单

使用 `buyer01`：

```http
POST /api/purchase-orders/from-replenishment-plan/{planId}
```

检查：

- 只有 `APPROVED` 计划可生成。
- 返回 `reusedExistingOrders=false`。
- 按供应商拆分采购单。
- 同一供应商的多件商品合并到同一采购单。
- 初始状态为 `CREATED`。
- `orderedQuantity=补货明细 approvedQuantity`。
- `totalAmount` 等于各采购行金额之和。

再次调用同一接口：

- 返回原采购单 ID。
- `reusedExistingOrders=true`。
- 数据库不新增重复采购单。

保存：

```text
orderId = data.purchaseOrders[0].order.id
orderItemId = data.purchaseOrders[0].items[0].id
storeId = data.purchaseOrders[0].order.storeId
productId = data.purchaseOrders[0].items[0].productId
orderedQuantity = data.purchaseOrders[0].items[0].orderedQuantity
```

---

## 3. 非 APPROVED 计划拦截

选择 DRAFT、PENDING、REJECTED 计划调用生成接口。

预期：提示只有已审批通过的补货计划可以生成采购单，数据库不新增数据。

---

## 4. 采购单列表与详情

```http
GET /api/purchase-orders?page=1&size=20
GET /api/purchase-orders/{orderId}
```

支持筛选：

```text
keyword
replenishmentPlanId
storeId
supplierId
status
startDate
endDate
```

权限检查：

- `PURCHASER` 可查看全部采购单。
- `OPERATOR` 只能查看由自己的补货计划生成的采购单。
- 采购单详情返回 `items` 和 `inboundRecords`。

---

## 5. 供应商确认

```http
POST /api/purchase-orders/{orderId}/confirm
```

```json
{
  "supplierConfirmationNo": "SUP-CONF-20260731-001",
  "expectedArrivalDate": "2026-08-03",
  "remark": "供应商已确认数量和交期"
}
```

检查：

- 仅 `PURCHASER` 可操作。
- `CREATED → CONFIRMED`。
- 写入供应商确认号、预计到货日期和确认时间。
- 确认操作不改变库存。
- 重复确认被拦截。
- 预计到货日期早于当天被拦截。

---

## 6. 发货前记录库存

```sql
SELECT current_quantity, in_transit_quantity, reserved_quantity
FROM inventory
WHERE store_id = <storeId>
  AND product_id = <productId>;
```

记录：

```text
beforeCurrent =
beforeInTransit =
```

---

## 7. 供应商发货

```http
POST /api/purchase-orders/{orderId}/ship
```

```json
{
  "shipmentNo": "SHIP-20260731-001",
  "remark": "供应商整单发货"
}
```

检查：

- `CONFIRMED → SHIPPED`。
- 每个明细 `shippedQuantity=orderedQuantity`。
- 当前库存不变。
- 在途库存增加采购数量。
- 重复发货被拦截，不会再次增加在途库存。

SQL 复核：

```sql
SELECT current_quantity, in_transit_quantity
FROM inventory
WHERE store_id = <storeId>
  AND product_id = <productId>;
```

---

## 8. 第一次部分到货

假设某个采购明细采购 100，本次先到 60：

```http
POST /api/purchase-orders/{orderId}/receive
```

```json
{
  "idempotencyKey": "INBOUND-ORDER-{orderId}-BATCH-01",
  "items": [
    {
      "purchaseOrderItemId": <orderItemId>,
      "receivedQuantity": 60
    }
  ],
  "remark": "第一批到货"
}
```

检查：

- 返回 `reusedExistingRequest=false`。
- 状态为 `PARTIALLY_RECEIVED`。
- 明细 `receivedQuantity=60`、`remainingQuantity=40`。
- 当前库存增加 60。
- 在途库存减少 60，仍保留 40。
- 新增一条 `inbound_record`。

同一订单有多个商品时，可以只提交其中一部分商品；未提交商品本批到货量视为 0。

---

## 9. 相同幂等号重复请求

完整重复第 8 步请求，保持 `idempotencyKey` 不变。

检查：

- 返回 `reusedExistingRequest=true`。
- 返回第一次的入库记录。
- 当前库存、在途库存、累计到货数量均不再变化。
- `inbound_record` 不新增第二条。

---

## 10. 第二次到货并完成

```http
POST /api/purchase-orders/{orderId}/receive
```

```json
{
  "idempotencyKey": "INBOUND-ORDER-{orderId}-BATCH-02",
  "items": [
    {
      "purchaseOrderItemId": <orderItemId>,
      "receivedQuantity": 40
    }
  ],
  "remark": "第二批到货并结清"
}
```

检查：

- 状态变为 `RECEIVED`。
- 明细累计到货等于采购数量。
- 剩余数量为 0。
- 当前库存再增加 40。
- 该采购产生的在途数量全部清零。
- 写入采购单 `receivedAt`。

---

## 11. 超收拦截

在剩余数量为 40 时尝试收 41，或完成后使用新幂等号继续收货。

预期：

- 返回业务失败。
- 不增加库存。
- 不减少在途。
- 不新增入库记录。

---

## 12. 非本采购单明细拦截

使用另一采购单的 `purchaseOrderItemId` 调用当前采购单 receive。

预期：提示到货明细不属于当前采购单，事务整体回滚。

---

## 13. 一次请求重复明细拦截

```json
{
  "idempotencyKey": "DUPLICATE-ITEM-TEST",
  "items": [
    {"purchaseOrderItemId": 1, "receivedQuantity": 10},
    {"purchaseOrderItemId": 1, "receivedQuantity": 10}
  ]
}
```

预期：同一采购明细不能重复出现，库存不变。

---

## 14. 取消采购单

另建一张处于 CREATED 或 CONFIRMED 的采购单：

```http
POST /api/purchase-orders/{orderId}/cancel
```

```json
{
  "reason": "供应商无法按期供货"
}
```

检查：

- `CREATED/CONFIRMED → CANCELLED`。
- 不修改库存。
- SHIPPED、PARTIALLY_RECEIVED、RECEIVED 状态不能取消。

---

## 15. 角色权限

使用 `operator01` 尝试：

```text
生成采购单
供应商确认
发货
入库
取消
```

均应返回 403。

运营人员可以查询由自己的补货计划生成的采购单，但不能查看其他运营人员计划对应的采购单。

---

## 16. 数据库最终核对

```sql
SELECT id, purchase_no, replenishment_plan_id, supplier_id,
       status, total_quantity, received_quantity,
       supplier_confirmation_no, shipment_no,
       confirmed_at, shipped_at, received_at
FROM purchase_order
WHERE id = <orderId>;

SELECT id, purchase_order_id, product_id,
       ordered_quantity, shipped_quantity, received_quantity
FROM purchase_order_item
WHERE purchase_order_id = <orderId>;

SELECT id, inbound_no, idempotency_key,
       total_received_quantity, received_by, received_at,
       CAST(detail_json AS CHAR) AS detail_json
FROM inbound_record
WHERE purchase_order_id = <orderId>
ORDER BY id;
```

最终应满足：

- `received_quantity <= shipped_quantity = ordered_quantity`。
- 采购单累计到货等于各明细累计到货之和。
- 每批到货只有一个唯一幂等号。
- 重复请求没有造成库存重复增加。

---

## 17. 原功能回归

阶段四完成后重新抽查：

1. 登录、退出和 Token 黑名单。
2. 阶段一预测、风险列表和风险详情。
3. 阶段二决策方案生成和预算分配。
4. 阶段三调拨审批、发货和收货。
5. 补货草稿、提交、审批通过和驳回。
6. 固定可乐 60 件、橙汁 40 件场景。
