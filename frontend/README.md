# 前端模块说明

## 1. 模块简介

本目录存放 Lab1 前端代码，负责实现：

- 注册页
- 登录页
- 任务列表页
- 任务详情页
- 任务创建页
- 任务编辑页

当前前端已接入：

- 基于 Pinia 的登录状态管理
- Axios 请求封装与统一错误处理
- 路由守卫
- 页面刷新后恢复登录态
- 与后端 `/api/auth/*`、`/api/tasks/*` 接口的联调

---

## 2. 技术栈

- Vue 3
- Vite
- Vue Router
- Pinia
- Axios
- Element Plus

---

## 3. 目录结构

```text
frontend/
├─ src/
│  ├─ api/          # 接口请求封装
│  ├─ components/   # 公共组件
│  ├─ constants/    # 常量
│  ├─ router/       # 路由与导航守卫
│  ├─ stores/       # Pinia 状态管理
│  ├─ utils/        # 工具函数
│  ├─ views/        # 页面组件
│  ├─ App.vue
│  └─ main.js
├─ package.json
├─ package-lock.json
└─ vite.config.js
```

---

## 4. 环境要求

- Node.js 18+
- npm 9+

建议直接使用 Node.js 20。

---

## 5. 本地启动

```bash
cd frontend
npm install
npm run dev
```

默认访问地址：

- `http://127.0.0.1:5173`

如果 `5173` 已被占用，Vite 会自动切换到其他空闲端口，例如：

- `http://127.0.0.1:5174`

---

## 6. 构建命令

```bash
cd frontend
npm run build
```

构建产物输出到：

- `frontend/dist/`

---

## 7. 开发配置

### 7.1 代理配置

文件：

- `frontend/vite.config.js`

当前开发代理配置如下：

- 前端本地端口：`5173`
- `/api` 代理目标：`http://localhost:8081`

这意味着前端代码里应继续使用相对路径，例如：

- `/api/auth/login`
- `/api/tasks`

而不需要手写完整后端域名。

### 7.2 登录态与鉴权

相关文件：

- `src/stores/auth.js`
- `src/api/request.js`
- `src/router/index.js`
- `src/main.js`

当前行为：

- 登录成功后将 token 保存到 `localStorage`
- 请求拦截器自动注入 `Authorization: Bearer <token>`
- 响应拦截器统一处理后端错误响应
- 页面刷新后会自动调用 `/api/auth/me` 恢复用户信息
- 未登录访问 `/tasks*` 会被重定向到 `/login`

### 7.3 任务模块数据流

相关文件：

- `src/api/task.js`
- `src/stores/task.js`
- `src/views/TaskListView.vue`
- `src/views/TaskDetailView.vue`
- `src/views/TaskEditView.vue`

当前约定：

- `src/api/request.js` 在成功时直接返回统一响应体 `res.data`
- `task store` 按 `{ code, message, data }` 结构读取后端响应
- 业务错误由请求层统一提示，页面只额外处理真正的网络错误

---

## 8. 常见开发操作

### 安装新依赖

```bash
cd frontend
npm install <package-name>
```

### 检查生产构建是否通过

```bash
cd frontend
npm run build
```

### 修改代理目标端口

如需修改后端端口，请同步调整：

- `frontend/vite.config.js`
- 以及后端配置中的 `server.port`

---

## 9. 当前注意事项

- 当前使用 Element Plus 全量引入，实现简单，但打包体积相对较大
- 若需优化体积，可后续改为按需引入
- 若后端未启动，前端页面可打开，但登录、注册、任务接口将无法正常调用

