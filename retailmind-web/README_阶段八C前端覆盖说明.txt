RetailMind 阶段八 C：真实 Agent 对话工作台前端覆盖说明

覆盖位置：
C:\code\RetailMind\retailmind-web

建议直接把增量包中的 retailmind-web 文件夹复制到：
C:\code\RetailMind

本包不会覆盖：
- retailmind-web\.env
- node_modules
- dist
- .idea / .vscode
- Java 或 Python Agent 源码

覆盖后执行：
cd C:\code\RetailMind\retailmind-web
pnpm.cmd build
pnpm.cmd dev

同时保持：
Java 后端：http://localhost:8080
Python Agent：http://localhost:8090
Vue 前端：http://localhost:5173

详细验收见：
retailmind-web\docs\阶段八C_真实Agent对话工作台_覆盖与验收说明.md
