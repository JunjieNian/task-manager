
`frontend/README.md`

```md
# 前端模块说明

## 1. 模块简介
本目录用于存放 Lab1 前端代码，负责实现注册页、登录页、任务列表页、任务详情页以及任务创建、编辑、删除等页面与交互逻辑。

前端需保证：
- 页面逻辑清晰
- 基本交互顺畅
- 错误提示合理
- 登录状态在页面刷新后仍能保持

## 2. 计划技术栈
- Vue 3
- Vite
- Vue Router
- Pinia
- Axios
- Element Plus

## 3. 当前阶段目标
本阶段主要完成以下内容：
- 初始化 Vue3 工程
- 配置 Router、Pinia、Axios
- 搭建基础页面结构
- 预留认证模块与任务模块开发位置
- 为后续前后端联调做好准备

## 4. 建议目录结构
```text
frontend/
├─ src/
│  ├─ api/
│  ├─ assets/
│  ├─ components/
│  ├─ router/
│  ├─ stores/
│  ├─ utils/
│  ├─ views/
│  │  ├─ LoginView.vue
│  │  ├─ RegisterView.vue
│  │  ├─ TaskListView.vue
│  │  ├─ TaskDetailView.vue
│  │  └─ TaskEditView.vue
│  ├─ App.vue
│  └─ main.js
├─ package.json
└─ vite.config.js