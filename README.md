# Lab1 协作式任务管理系统

## 1. 项目简介
本项目为软件工程课程 Lab1，实现一个前后端分离、基于数据库的协作式任务管理系统最小可运行版本。
Lab1 阶段主要完成以下功能：

- 用户注册
- 用户登录
- 登录状态维护
- 个人任务的创建、查看、修改、删除
- 不同用户之间的任务数据隔离

本系统后续将作为后续 Lab 的基础，继续扩展团队协作、权限控制、复杂业务等功能。

---

## 2. 技术栈
### 前端
- Vue 3
- Vite
- Vue Router
- Pinia
- Axios
- Element Plus

### 后端
- Spring Boot 3
- Spring Web
- Spring Validation
- Spring Data JPA

### 数据库
- MySQL 8（本机连接与 `application-local.yml` 配置步骤见 `backend/README.md`）

### 认证与安全
- JWT
- BCrypt

---

## 3. 项目结构
```text
Lab1/
├─ README.md
├─ docs/
│  ├─ api.md
│  ├─ database.md
│  ├─ team-roles.md
│  └─ team-rules.md
├─ backend/
│  └─ README.md
└─ frontend/
   └─ README.md