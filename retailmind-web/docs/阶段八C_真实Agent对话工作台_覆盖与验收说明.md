# RetailMind 阶段八 C：真实 Agent 对话工作台

## 1. 本阶段目标

将原来的 Java Tool Gateway 页面升级为真实的 Python Agent 对话工作台。前端只展示 Python Agent 实际返回的节点、工具事实、规则引用、回答和人工确认，不播放伪造步骤。

链路：

```text
Vue 5173
→ FastAPI 8090
→ LangGraph
→ DeepSeek
→ Java 受控工具 8080
→ Qdrant 规则检索
→ 人工确认后恢复 LangGraph
```

## 2. 修改文件

```text
retailmind-web/.env.example
retailmind-web/vite.config.js
retailmind-web/src/api/pythonAgent.js
retailmind-web/src/utils/agentRequest.js
retailmind-web/src/utils/agentSse.js
retailmind-web/src/components/MarkdownRenderer.vue
retailmind-web/src/views/AgentWorkbenchView.vue
```

没有修改 Java 后端、Python Agent、数据库、IDE 配置或本地 `.env`。

## 3. 启动顺序

### Java 后端

```powershell
cd C:\code\RetailMind\retailmind-server
mvn spring-boot:run
```

端口：`8080`

### Python Agent

```powershell
conda activate retailmind-agent
cd C:\code\RetailMind\retailmind-agent
python -m uvicorn app.main:app --host 0.0.0.0 --port 8090 --reload
```

端口：`8090`

### Vue 前端

```powershell
cd C:\code\RetailMind\retailmind-web
pnpm.cmd build
pnpm.cmd dev
```

端口：`5173`

本次没有增加 npm 依赖，不需要重新执行 `pnpm install`。

## 4. Vite 代理

新增：

```env
VITE_AGENT_API_BASE_URL=/agent-api
VITE_AGENT_PROXY_TARGET=http://localhost:8090
```

开发环境中：

```text
/agent-api/* → http://localhost:8090/*
/api/*       → http://localhost:8080/api/*
```

即使本地 `.env` 没有新增这两项，Vite 也会使用上述默认值。

## 5. 页面功能

- DeepSeek、Java 后端、Qdrant 状态展示。
- 本机保存最近 12 个对话，不保存 JWT。
- 可选门店、商品和预测周期上下文。
- 只读分析与“允许准备补货草稿”模式。
- SSE 实时展示 LangGraph 节点。
- Markdown 标题、表格、列表、代码块和引用渲染。
- Qdrant 规则引用及相似度展示。
- `WAITING_CONFIRMATION` 人工确认卡片。
- 批准或拒绝后调用 LangGraph resume。
- 根据 `taskId` 查看 Java 编排步骤、工具审计和确认记录。
- 64 位任务 ID 全程按字符串处理。
- Python Agent 离线、401、超时和执行失败提示。

## 6. 验收流程

使用 `operator01` 登录。

### 只读分析

输入：

```text
分析杭州滨江店薯片番茄味70g未来7天库存风险，不创建草稿
```

保持“只读分析”。预期：

- 状态最终为“已完成”。
- 展示真实执行步骤。
- 展示 Java 工具事实和规则引用。
- 没有人工确认卡片。
- 没有创建补货计划。

### 写操作人工确认

输入：

```text
分析杭州滨江店薯片番茄味70g未来7天库存风险，并准备补货草稿
```

打开“允许准备补货草稿”。预期：

- 状态进入“等待人工确认”。
- 确认卡片展示 Java 计算的建议量。
- 点击“确认创建草稿”后状态变为“已完成”。
- 确认状态变为“已执行”。
- 回答显示补货计划编号。
- “补货计划与审批”中出现来源 `AGENT`、状态 `DRAFT` 的计划。

### 拒绝写操作

重新发起需要草稿的请求，在确认卡片点击“拒绝”。预期：

- 状态为“已取消”。
- 确认状态为“已拒绝”。
- 不创建补货计划。

### Java 审计

点击回答底部“查看 Java 任务审计”。预期可查看：

- Python 编排步骤；
- Java 工具调用记录；
- 人工确认记录；
- 实际请求与响应 JSON。

## 7. 安全边界

- 前端不会直接调用库存写接口。
- DeepSeek 不直接访问 MySQL。
- 补货数量由 Java 确定性规则计算。
- 写操作必须经过 Python interrupt、用户确认和 Java 校验。
- Agent 只能创建 DRAFT 草稿，不能自动提交、审批或修改库存。
