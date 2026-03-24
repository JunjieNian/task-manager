# 后端模块说明

## 1. 模块简介
本目录用于存放 Lab1 后端代码，负责实现用户注册、用户登录、登录状态维护以及个人任务的增删改查接口。

后端需保证：
- 用户密码不明文存储
- 未登录用户不能访问任务接口
- 用户只能查看和操作自己的任务
- 接口数据正确保存到数据库中

## 2. 计划技术栈
- Spring Boot 3
- Spring Web
- Spring Validation
- Spring Data JPA
- MySQL 8
- JWT
- BCrypt

## 3. 当前阶段目标
本阶段主要完成以下内容：
- 初始化 Spring Boot 工程
- 搭建基础分层结构
- 配置数据库连接
- 预留认证模块与任务模块开发位置
- 提供统一异常处理与统一响应格式

## 4. 建议目录结构
```text
backend/
├─ src/main/java/com/example/lab1/
│  ├─ common/
│  ├─ config/
│  ├─ controller/
│  ├─ dto/
│  ├─ entity/
│  ├─ exception/
│  ├─ repository/
│  ├─ security/
│  ├─ service/
│  └─ Lab1Application.java
├─ src/main/resources/
│  ├─ application.yml
│  └─ schema.sql
└─ pom.xml