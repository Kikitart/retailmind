# RetailMind

> 连锁零售经营分析与智能补货决策平台  
> 以 Java 业务后端为核心，结合 Agent 工具调用、RAG 规则检索与人工确认，完成从库存风险识别到补货执行的业务闭环。

## 项目简介

RetailMind 面向连锁零售场景，围绕门店库存、商品销量、补货计划、门店调拨、采购审批、供应商发货和入库复盘等业务构建完整流程。

系统采用 Java 后端承载权限、事务、状态机、库存计算和订单等确定性业务；Python Agent 负责自然语言理解、流程编排和知识检索。大模型不能直接访问数据库，只能通过受控工具调用 Java 接口，并在涉及写操作时等待人工确认。

## 核心功能

- 需求预测：根据历史销量生成 7 天、14 天等周期的需求预测结果。
- 库存风险：识别缺货、低库存、库存积压等风险，并提供风险明细和趋势分析。
- 智能决策：根据库存风险生成调拨或补货建议，采用“调拨优先、采购兜底”的处理思路。
- 补货计划：支持草稿创建、运营提交、采购审批、驳回和状态查询。
- 门店调拨：支持调拨建议、调拨单审批、出库、在途和收货流程。
- 采购执行：支持采购单生成、供应商确认、发货、在途、收货和入库。
- 效果复盘：记录库存流水、预测误差和补货效果，支持经营分析。
- Agent 助手：通过自然语言完成库存风险分析、工具调用、RAG 检索和补货草稿准备。
- 人工确认：Agent 涉及写操作时暂停执行，确认后才允许创建业务草稿。
- 任务审计：记录 Agent 的任务、编排步骤、工具调用、请求参数、响应结果和确认记录。

## 技术栈

### Java 后端

- Spring Boot
- Spring MVC
- MyBatis
- MySQL
- Redis
- RabbitMQ
- JWT
- Maven

### Python Agent

- FastAPI
- LangGraph
- DeepSeek API
- Qdrant
- SSE
- Python 3.12

### Web 前端

- Vue 3
- Vite
- Element Plus
- Axios
- Pinia
- Vue Router

### 基础设施

- Docker / Docker Compose
- MySQL
- Redis
- RabbitMQ
- Qdrant
- MinIO

## 系统架构

```text
┌────────────────────────────────────────────┐
│               Vue 3 前端                   │
│  经营看板 / 库存风险 / 补货 / 调拨 / Agent │
└───────────────────┬────────────────────────┘
                    │ HTTP / SSE
        ┌───────────┴───────────┐
        │                       │
┌───────▼────────┐      ┌───────▼────────────┐
│ Java 业务后端   │      │ Python Agent 服务   │
│ Spring Boot     │◄────►│ FastAPI + LangGraph │
│ 权限/事务/状态机 │ 工具 │ DeepSeek + RAG      │
└───────┬────────┘ 调用 └────────┬───────────┘
        │                         │
┌───────▼─────────────────────────▼───────────┐
│ MySQL / Redis / RabbitMQ / Qdrant / MinIO   │
└─────────────────────────────────────────────┘
```

## 核心业务流程

```text
需求预测
   ↓
库存风险识别
   ↓
生成经营决策方案
   ↓
优先门店调拨 ──────┐
   ↓                │
剩余缺口生成补货计划 │
   ↓                │
运营提交             │
   ↓                │
采购审批             │
   ↓                │
生成采购单           │
   ↓                │
供应商确认与发货      │
   ↓                │
在途与入库 ◄─────────┘
   ↓
库存流水与效果复盘
```

## Agent 执行流程

```text
用户自然语言问题
   ↓
意图识别与实体解析
   ↓
创建 Java Agent 任务
   ↓
规划需要调用的业务工具
   ↓
查询库存 / 销量 / 风险 / 供应商规则
   ↓
Qdrant 检索相关业务规则
   ↓
生成分析结果
   ↓
如涉及写操作：暂停并等待人工确认
   ↓
确认后恢复执行并创建 DRAFT 业务草稿
```

Agent 只负责理解、编排和解释，库存、销量、补货量、权限与状态流转均由 Java 后端控制。

## 工程设计

### 状态机

补货计划通过明确的状态流转限制非法操作：

```text
DRAFT
  ↓ 运营提交
PENDING
  ├─→ APPROVED
  └─→ REJECTED
```

只有处于正确状态并具备对应角色权限的用户，才能执行下一步操作。

### 权限边界

- 运营人员：查看风险、生成方案、创建和提交补货计划。
- 采购人员：审批补货计划、执行采购流程。
- Agent：查询业务数据并准备草稿，不允许绕过审批或直接修改库存。

前端负责优化操作体验，后端进行最终权限校验。

### 幂等与可靠消息

- 写操作通过业务唯一键和幂等校验避免重复提交。
- 数据库唯一约束作为最终兜底。
- 业务状态变更与待发送事件通过 Outbox 方式落库。
- 后台任务将事件投递至 RabbitMQ，并支持失败重试和审计。

### SSE 流式执行

Agent 使用 SSE 将任务节点实时推送到前端。后台执行与浏览器连接解耦，流式连接中断后任务仍可继续执行，前端可根据 `threadId` 恢复最终结果。

## 目录结构

```text
RetailMind
├─ retailmind-server/     # Spring Boot Java 业务后端
├─ retailmind-agent/      # FastAPI + LangGraph Agent 服务
├─ retailmind-web/        # Vue 3 前端
├─ knowledge/             # RAG 业务规则知识库
├─ data-generator/        # 模拟数据生成脚本
├─ deploy/                # Docker Compose 与部署配置
├─ docs/                  # 项目设计与验收文档
├─ .gitignore
└─ README.md
```

## 本地运行

### 1. 环境要求

- JDK 21
- Maven 3.9+
- Node.js 20+
- pnpm
- Python 3.12
- Docker / Docker Compose

### 2. 启动基础设施

进入部署目录：

```bash
cd deploy
docker compose up -d
```

默认使用的基础服务包括 MySQL、Redis、RabbitMQ、Qdrant 和 MinIO。请根据本地环境修改配置文件中的地址和端口。

### 3. 启动 Java 后端

```bash
cd retailmind-server
mvn clean test
mvn spring-boot:run
```

默认地址：

```text
http://localhost:8080
```

### 4. 启动 Python Agent

复制示例环境变量：

```powershell
cd retailmind-agent
copy .env.example .env
```

Linux/macOS：

```bash
cp .env.example .env
```

安装依赖并启动：

```bash
pip install -r requirements.txt
python -m uvicorn app.main:app --host 0.0.0.0 --port 8090 --reload
```

默认地址：

```text
http://localhost:8090
```

请在本地 `.env` 中填写模型服务、Java 后端和 Qdrant 等配置。不要将真实密钥提交到 Git。

### 5. 启动 Vue 前端

```bash
cd retailmind-web
pnpm install
pnpm dev
```

默认地址：

```text
http://localhost:5173
```

本地开发通过 Vite Proxy 将 `/api` 转发至 Java 后端，将 `/agent-api` 转发至 Python Agent。

## 配置安全

仓库只保留示例配置：

```text
.env.example
application-local-secrets.example.yaml
```

以下文件已通过 `.gitignore` 排除，不应上传：

```text
.env
application-local-secrets.yaml
node_modules/
target/
.idea/
```

## 接口与测试

项目中包含：

- Java 单元测试与领域规则测试
- Python Agent 流程测试
- Apifox 接口验收文档
- Agent 工具调用审计
- 多轮对话任务隔离测试
- 写操作人工确认测试
- SSE 流式响应与中断恢复测试

Java 测试：

```bash
cd retailmind-server
mvn test
```

Python 测试：

```bash
cd retailmind-agent
python -m pytest
```

前端构建检查：

```bash
cd retailmind-web
pnpm build
```

## 项目亮点

- Java 承载确定性业务，大模型不直接操作数据库。
- 完整覆盖风险识别、调拨、补货、审批、采购、入库和复盘流程。
- 通过工具调用将 Agent 与真实业务接口连接，而不是仅生成文本。
- 使用 RAG 提供业务规则依据，降低模型幻觉。
- 写操作必须人工确认，避免 Agent 越权。
- 使用状态机、幂等、Outbox 和 RabbitMQ 提升业务可靠性。
- 支持任务审计、多轮任务隔离及 SSE 中断恢复。

## 后续改进

- 引入更完善的监控、日志检索和告警体系。
- 增加压测报告和容量评估。
- 完善异常事件补偿和死信处理后台。
- 优化需求预测算法和跨门店库存调度策略。
- 增加自动化部署和 CI/CD 流程。

## 项目说明

本项目用于学习、课程实践和技术交流。运行前请自行准备本地数据库、中间件及模型服务配置，仓库中不包含任何真实生产密钥。
