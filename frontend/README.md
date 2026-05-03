# 前端模块说明

## 1. 模块简介

本目录存放 Lab1 前端代码，实现注册/登录、任务列表与详情、任务新建与编辑等页面，并与后端 `/api/auth/*`、`/api/tasks/*` 联调。

## 2. 技术栈

- Vue 3、Vite、Vue Router、Pinia、Axios、Element Plus

## 3. 目录结构

```text
frontend/
+- index.html
+- vite.config.js
+- package.json
+- src/
   +- api/          # auth.js、task.js、request.js
   +- constants/    # 任务状态、优先级等
   +- router/
   +- stores/       # auth、task
   +- styles/       # theme.css（全局主题，在 main.js 引入）
   +- utils/
   +- views/        # Login、Register、Task* 等页面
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
```

## 5. 代理

见 `vite.config.js`：将 `/api` 代理到 `http://localhost:8081`（与后端默认端口一致；改端口时请同步修改后端 `server.port`）。

## 6. 请求与状态

- `src/api/request.js`：HTTP 成功且 `code === 0` 时返回 **`res.data` 全文**（`{ code, message, data }`）；业务从 **`data`** 取列表、详情等。
- `src/stores/auth.js`：JWT 由后端 **HttpOnly Cookie**（`access_token`）携带，**不**使用 `localStorage`/`sessionStorage`；`axios` 配置 `withCredentials: true`；刷新页调用 `/api/auth/me` 恢复 `userInfo`。
- `src/router/index.js`：未登录访问 `/tasks*` 重定向 `/login`。

## 7. 与文档对齐

- 接口路径、字段、错误码、任务列表 **keyword 与默认排序**：见仓库根目录 **`docs/api.md`**（尤其第 6.1 节）。

## 8. 其他

- 可定期执行 `npm audit`，必要时 `npm audit fix`。
- Element Plus 当前为全量引入，打包体积较大；可按需改为按需引入。