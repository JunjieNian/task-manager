# 前端模块说明

## 1. 模块简介

本目录存放 Lab1 / Lab2 / Lab3 前端代码，当前已实现：

- 注册 / 登录 / 刷新页会话恢复
- 个人任务列表、详情、新建、编辑、快捷完成
- 我的任务聚合页（个人任务 + 分配给我的团队任务）
- 我的团队页、团队空间页、成员管理、团队任务管理
- 个人 / 团队任务依赖面板（前置 / 后继、添加 / 删除、阻塞提示）
- 团队活动日志、Owner 转让所有权等 Lab3 交互
- **任务操作日志（Lab4）**：个人 / 团队任务详情与团队空间抽屉中的操作记录展示（`TaskLogList.vue`）

并与后端 `/api/auth/*`、`/api/tasks/*`、`/api/teams/*`、`/api/my-tasks` 等接口联调。

## 2. 技术栈

- Vue 3、Vite、Vue Router、Pinia、Axios、Element Plus

## 3. 目录结构

```text
frontend/
+- index.html
+- vite.config.js
+- package.json
+- src/
   +- api/          # auth、task、team、dependency、activity、myTask、request
   +- components/   # 依赖面板、活动日志、成员角色弹窗、任务编辑弹窗、转让所有权弹窗
   +- constants/    # 任务状态、优先级、团队角色等
   +- router/
   +- stores/       # auth、task、team、dependency、myTask
   +- styles/       # theme.css（全局主题，在 main.js 引入）
   +- utils/
   +- views/        # Login、Register、MyTask、MyTeams、Task*、TeamSpace 等页面
   +- App.vue
   +- main.js
```

说明：`theme.css` 为**全局 CSS**，不要使用 Vue 单文件组件中的 `:deep()`（构建后不会转换）。

## 4. 命令

```bash
cd frontend
npm install
npm run dev      # 默认 http://127.0.0.1:5173
npm run build    # 输出到 dist/
npm test         # 冒烟：执行 production build（当前无独立单元测试框架）
```

## 5. 代理

见 `vite.config.js`：将 `/api` 代理到 `http://localhost:8081`（与后端默认端口一致；改端口时请同步修改后端 `server.port`）。

## 6. 请求与状态

- `src/api/request.js`：HTTP 成功且 `code === 0` 时返回 **`res.data` 全文**（`{ code, message, data }`）；业务从 **`data`** 取列表、详情等。
- `src/stores/auth.js`：JWT 由后端 **HttpOnly Cookie**（`access_token`）携带，**不**使用 `localStorage`/`sessionStorage`；`axios` 配置 `withCredentials: true`；刷新页调用 `/api/auth/me` 恢复 `userInfo`。
- `src/router/index.js`：未登录访问 `/tasks*`、`/teams*`、`/my-tasks` 重定向 `/login`。
- `src/stores/dependency.js`：统一管理个人任务 / 团队任务依赖缓存。
- `src/stores/myTask.js`：维护跨团队聚合的“分配给我的团队任务”列表。

## 7. 与文档对齐

- 接口路径、字段、错误码、任务列表 **keyword 与默认排序**：见仓库根目录 **`docs/api.md`**。
- 团队生命周期、依赖规则、活动日志等 Lab3 交互：见 **`docs/api.md`** 与 **`docs/lab3_decisions.md`**。

## 8. 当前主要页面 / 组件

- `src/views/MyTaskView.vue`：聚合展示个人任务与“分配给我的团队任务”
- `src/views/TaskListView.vue` / `TaskDetailView.vue` / `TaskEditView.vue`：个人任务页面
- `src/views/MyTeamsView.vue`：团队列表与创建团队
- `src/views/TeamSpaceView.vue`：团队任务、成员管理、依赖面板入口、活动日志入口
- `src/components/TaskDependencyPanel.vue`：前置 / 后继依赖、环依赖前端提示、阻塞提示
- `src/components/TeamActivityList.vue`：团队活动日志分页展示
- `src/components/TransferOwnerDialog.vue`：Owner 转让所有权弹窗

## 9. 其他

- 可定期执行 `npm audit`，必要时 `npm audit fix`（生产依赖 axios 等可通过升级修复；`esbuild` 相关告警来自 Vite 开发依赖，需升级 Vite 8 才能完全消除，对本地 Lab 运行影响有限）。
- Element Plus 当前为全量引入，打包体积较大；可按需改为按需引入。
