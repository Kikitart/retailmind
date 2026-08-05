# RetailMind Web

RetailMind 阶段七 Vue 3 前端。当前目录原本为空，因此本包是首次前端工程初始化，不会修改 `retailmind-server`、本地密钥或 IDE 配置。

## 环境

- Node.js 20.19+（你的 Node.js 24 可直接使用）
- pnpm 10+
- Java 后端运行在 `http://localhost:8080`

## 启动

```powershell
cd C:\code\RetailMind\retailmind-web
Copy-Item .env.example .env
pnpm.cmd install
pnpm.cmd dev
```

访问 `http://localhost:5173`。

## 构建

```powershell
pnpm.cmd build
```

## 当前能力

- 登录、JWT 与角色菜单
- 经营驾驶舱
- 库存风险与需求预测
- 智能决策方案
- 补货计划与审批
- 门店调拨
- 采购、发货与入库
- 库存流水与效果复盘
- 消息中心与带 Token 的 SSE
- 定时任务管理
- Java Agent 工具底座工作台

AI 工作台当前明确标识为“Java 工具底座模式”。DeepSeek、LangGraph、RAG 和自动工具规划将在后续 Python Agent 阶段接入，不播放虚假 AI 步骤。
