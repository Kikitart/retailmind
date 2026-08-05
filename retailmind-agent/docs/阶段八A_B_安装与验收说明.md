# 阶段八 A+B：DeepSeek LangGraph Agent 与 Qdrant RAG

## 覆盖范围

本包首次创建 `retailmind-agent` 和 `knowledge`，并给 Java 增加三个受控编排接口，使 Python 节点能够写入现有 Agent 任务时间线并正确结束只读任务。

## 启动顺序

1. Ubuntu Docker：MySQL、Redis、RabbitMQ、Qdrant。
2. Java：`mvn spring-boot:run`，端口 8080。
3. Python：`python -m uvicorn app.main:app --port 8090 --reload`。
4. Vue 完整接入将在下一小阶段基于本地最新 V9 前端进行。

## 最小验收

1. `.env` 暂设 `LLM_PROVIDER=mock`。
2. `python -m pip install -r requirements-dev.txt`。
3. `python -m pytest`。
4. `python -m scripts.ingest_knowledge`。
5. 启动 Python，访问 `/health`。
6. 使用 Java Token 调用 `/api/v1/agent/chat`，`autoPrepareWrite=false`。
7. 换成建议量大于 0 的门店商品，并设 `autoPrepareWrite=true`，应返回 `WAITING_CONFIRMATION`。
8. 调用 `/api/v1/agent/threads/{threadId}/resume`，Body `{ "approved": true }`，应创建 `sourceType=AGENT` 的 DRAFT 计划。
9. 再把 `.env` 改为 `LLM_PROVIDER=deepseek` 并填写密钥，重复自然语言测试。

## 为什么默认使用 SQLite Checkpoint

当前基础 Redis 容器未确认具备 RedisJSON 与 RediSearch。官方 Redis LangGraph Checkpointer 需要这些模块，因此本包默认使用 LangGraph SQLite 持久化，普通 Redis只保存会话缓存。若以后替换为 Redis Stack，可安装 `requirements-redis-checkpoint.txt` 再切换。
