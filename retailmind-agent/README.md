# RetailMind Python Agent

这是 RetailMind 的完整 Python Agent 服务骨架，使用 FastAPI、LangGraph、DeepSeek、Qdrant 与 Java 受控工具网关。

## 职责边界

- Python Agent：理解自然语言、实体解析、工具规划、RAG、回答解释、LangGraph 人工中断。
- Java 后端：真实库存/销量、确定性补货公式、权限、幂等、审计、补货计划写入与审批状态机。
- DeepSeek：意图抽取与自然语言表达；不能直接修改数据库，也不能自行决定补货数量。
- Qdrant：检索业务规则；默认的本地哈希向量不需要下载模型，后续可替换为正式中文 embedding。

## 首次安装

```powershell
cd C:\code\RetailMind\retailmind-agent
conda activate retailmind-agent
python -m pip install -r requirements-dev.txt
Copy-Item .env.example .env
```

编辑 `.env`：

1. 把 `DEEPSEEK_API_KEY` 替换为真实密钥；
2. 确认 Java 是 `http://localhost:8080`；
3. 确认 Qdrant/Redis 的虚拟机 IP；
4. 首次不使用 DeepSeek 时，可设 `LLM_PROVIDER=mock`。

## 建立知识库

```powershell
python -m scripts.ingest_knowledge
```

若 Qdrant 暂时不可用，服务会回退到本地检索；`QDRANT_REQUIRED=true` 时则会启动失败并明确报错。

## 启动

```powershell
python -m uvicorn app.main:app --host 0.0.0.0 --port 8090 --reload
```

访问：

- Swagger：`http://localhost:8090/docs`
- 健康检查：`http://localhost:8090/health`
- 知识库状态：`http://localhost:8090/api/v1/knowledge/status`

## 当前 API

- `POST /api/v1/agent/chat`：执行一次 Agent 图。
- `POST /api/v1/agent/chat/stream`：SSE 输出真实节点更新。
- `POST /api/v1/agent/threads/{threadId}/resume`：人工确认后恢复 LangGraph。
- `GET /api/v1/agent/threads/{threadId}`：读取最近会话结果。
- `POST /api/v1/knowledge/reindex`：重新载入 `../knowledge`。

所有 Agent 请求必须带 Java 登录得到的：

```text
Authorization: Bearer <accessToken>
```

## 写操作安全流程

```text
DeepSeek理解问题
→ Python规划工具
→ Java工具查询与确定性计算
→ Java建议量 > 0
→ Java prepare 创建 PENDING 确认
→ LangGraph interrupt 暂停
→ 用户批准后 Java confirm 创建 DRAFT
→ 后续仍由运营提交、采购审批
```

## 测试

```powershell
python -m pytest
python -m scripts.smoke_java
```

Mock Agent 冒烟：先让 Java 8080 和 Python 8090 都运行，再执行：

```powershell
python -m scripts.smoke_agent_mock
```
