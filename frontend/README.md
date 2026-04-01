
`frontend/README.md`

```md
# 前端模块说明

## 1. 模块简�?
本目录用于存�?Lab1 前端代码，负责实现注册页、登录页、任务列表页、任务详情页以及任务创建、编辑、删除等页面与交互逻辑�?

前端需保证�?
- 页面逻辑清晰
- 基本交互顺畅
- 错误提示合理
- 登录状态在页面刷新后仍能保�?

## 2. 计划技术栈
- Vue 3
- Vite
- Vue Router
- Pinia
- Axios
- Element Plus

## 3. 当前阶段目标
本阶段主要完成以下内容：
- 初始�?Vue3 工程
- 配置 Router、Pinia、Axios
- 搭建基础页面结构
- 预留认证模块与任务模块开发位�?
- 为后续前后端联调做好准备

## 4. 建议目录结构
```text
frontend/
├─ src/
�? ├─ api/
�? ├─ assets/
�? ├─ components/
�? ├─ router/
�? ├─ stores/
�? ├─ utils/
�? ├─ views/
�? �? ├─ LoginView.vue
�? �? ├─ RegisterView.vue
�? �? ├─ TaskListView.vue
�? �? ├─ TaskDetailView.vue
�? �? └─ TaskEditView.vue
�? ├─ App.vue
�? └─ main.js
├─ package.json
└─ vite.config.js
```

## 5. 本地启动

```bash
# 进入前端目录
cd frontend

# 安装依赖
npm install

# 启动开发服务器（默�?http://localhost:5173�?
npm run dev
```

> 开发服务器已配�?`/api` 反向代理，会自动将接口请求转发到后端 `http://localhost:8081`，联调时无需修改任何配置�?

## 6. 分工说明

### Member C �?`feature/frontend-auth`

负责认证模块，需填充以下文件�?

| 文件 | 需完成的内�?|
|------|-------------|
| `src/views/LoginView.vue` | 登录表单、调�?`authApi.login`、成功后跳转 `/tasks` |
| `src/views/RegisterView.vue` | 注册表单、调�?`authApi.register`、成功后跳转 `/login` |
| `src/stores/auth.js` | `login` / `register` / `logout` / `fetchMe` actions，token 持久化到 `localStorage` |
| `src/api/request.js` | 请求拦截器（注入 `Authorization: Bearer <token>`）、响应拦截器（统一处理 `code !== 0` 错误�?01 时跳转登录页�?|
| `src/router/index.js` | 添加导航守卫：未登录访问 `/tasks` 重定向到 `/login`，已登录访问 `/login|/register` 重定向到 `/tasks` |

---

### Member D �?`feature/frontend-task`

负责任务模块，需填充以下文件�?

| 文件 | 需完成的内�?|
|------|-------------|
| `src/views/TaskListView.vue` | 任务列表展示、按状�?优先级筛选、新�?编辑/删除操作 |
| `src/stores/task.js` | `fetchTasks` / `createTask` / `updateTask` / `deleteTask` actions |
| `src/views/TaskDetailView.vue` | （新建）任务详情页，展示完整字段 |
| `src/views/TaskEditView.vue` | （新建）任务创建/编辑表单�?|
