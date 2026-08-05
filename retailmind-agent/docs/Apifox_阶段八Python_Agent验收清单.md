# Apifox：阶段八 Python Agent 验收清单

## 前置条件

- Java：`http://localhost:8080` 正常运行。
- Python：`http://localhost:8090` 正常运行。
- 已使用 `operator01/password` 登录 Java，并把 `data.accessToken` 保存为 `operatorToken`。
- Mock 验收阶段：`.env` 设置 `LLM_PROVIDER=mock`。

## 1. 健康检查

```http
GET http://localhost:8090/health
```

预期：`status=UP`、`javaBackend=UP`，知识库至少有 `localChunkCount > 0`。

## 2. Qdrant 状态

```http
GET http://localhost:8090/api/v1/knowledge/status
```

若 Qdrant 已启动，预期 `qdrantAvailable=true`；否则应自动使用本地规则检索。

## 3. 只读库存分析

```http
POST http://localhost:8090/api/v1/agent/chat
Authorization: Bearer {{operatorToken}}
Content-Type: application/json
```

```json
{
  "message": "分析杭州滨江店薯片番茄味70g未来7天库存风险，不创建草稿",
  "autoPrepareWrite": false
}
```

记录：`threadId`、`taskId`。

预期：

- `intent=INVENTORY_ANALYSIS`；
- `status=SUCCEEDED`；
- Java 任务中心能看到 planning、tool、retrieval、llm 节点；
- 工具事实对应杭州滨江店与薯片番茄味70g；
- 回答带规则引用。

## 4. 缺失参数追问

```json
{
  "message": "帮我生成补货草稿"
}
```

预期：`status=NEEDS_CLARIFICATION`，提示补充门店和商品，不调用写工具。

## 5. 自动准备写操作

选择库存风险中心中 `建议补货 > 0` 的真实门店商品：

```json
{
  "message": "为杭州滨江店薯片番茄味70g生成未来7天补货建议并准备草稿",
  "autoPrepareWrite": true
}
```

预期：

- Java `calculate_replenishment` 返回真实建议数量；
- Python 不修改该数量；
- 返回 `status=WAITING_CONFIRMATION`；
- `confirmation.confirmationId` 不为空；
- Java 任务状态也为 `WAITING_CONFIRMATION`；
- 此时补货计划尚未创建。

## 6. 人工批准恢复 LangGraph

```http
POST http://localhost:8090/api/v1/agent/threads/{{threadId}}/resume
Authorization: Bearer {{operatorToken}}
Content-Type: application/json
```

```json
{
  "approved": true
}
```

预期：

- `status=SUCCEEDED`；
- 创建 `sourceType=AGENT`、`status=DRAFT` 的补货计划；
- 数量等于 Java 计算建议；
- 后续仍需运营提交和采购审批。

## 7. 人工拒绝

另建一条任务，在等待确认后调用同一恢复接口：

```json
{
  "approved": false
}
```

预期：`status=CANCELLED`，Java 确认记录为 `REJECTED`，不创建补货计划。

## 8. SSE 节点流

```http
POST http://localhost:8090/api/v1/agent/chat/stream
Authorization: Bearer {{operatorToken}}
Content-Type: application/json
```

Body 与只读分析相同。预期依次收到真实节点更新和 `final` 结果，不得播放固定假步骤。

## 9. DeepSeek 验收

将 `.env` 修改为：

```env
LLM_PROVIDER=deepseek
DEEPSEEK_API_KEY=真实密钥
```

重启 Python 服务，重复第 3、5 项。检查自然语言意图识别、规则引用和解释质量。
