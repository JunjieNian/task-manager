# 后端模块说明

## 1. 模块简介

本目录存放 Lab1 / Lab2 / Lab3 后端代码，负责提供：

- 用户注册、登录、获取当前用户
- **个人任务**列表、详情、新建、更新、删除（`/api/tasks`）
- **团队协作（Lab2）**：团队、成员、团队任务、「我的任务」等接口
- **任务依赖（Lab3）**：
  - 个人任务依赖：`/api/tasks/{taskId}/dependencies`
  - 团队任务依赖：`/api/teams/{teamId}/tasks/{taskId}/dependencies`
- **团队生命周期（Lab3）**：
  - `POST /api/teams/{teamId}/leave`
  - `POST /api/teams/{teamId}/transfer-owner`
  - `DELETE /api/teams/{teamId}`
- **团队活动日志（Lab3）**：`GET /api/teams/{teamId}/activities`
- **任务操作日志（Lab4）**：
  - 个人任务：`GET /api/tasks/{taskId}/logs`（成员 B 负责写入接入）
  - 团队任务：`GET /api/teams/{teamId}/tasks/{taskId}/logs`（成员 C 负责；写入覆盖创建 / 状态 / 基本信息 / 负责人 / 删除 / 依赖 / 离队 unassign）
- JWT 鉴权、统一错误响应

后端当前默认要求：

- 除 `/api/auth/register`、`/api/auth/login` 外，**其余 `/api/**` 需登录**（见 `SecurityConfig`）
- 个人任务仍按用户隔离；团队资源按 `TeamPermissionService` 与成员关系校验
- 所有接口按统一响应体 `{ code, message, data }` 返回

---

## 2. 技术栈

- Spring Boot 3
- Spring Web
- Spring Security
- Spring Validation
- Spring Data JPA
- MySQL 8
- JWT
- BCrypt

---

## 3. 目录结构

```text
backend/
├─ pom.xml
└─ src/
   ├─ main/
   │  ├─ java/com/example/lab1/
   │  │  ├─ common/
   │  │  ├─ config/
   │  │  ├─ controller/
   │  │  ├─ dto/
   │  │  ├─ entity/
   │  │  ├─ exception/
   │  │  ├─ repository/
   │  │  ├─ security/
   │  │  ├─ service/
   │  │  └─ Lab1Application.java
   │  └─ resources/
   │     ├─ application.yml
   │     ├─ application-local.yml.example
   │     └─ schema.sql
   └─ test/
```

---

## 4. 环境要求

- JDK 17+
- Maven 3.6.3+
- MySQL 8

注意：

- 本工程 **未包含** `mvnw`，请先确认本机已安装 Maven
- 如果本机只有 Java 11，将无法正常编译和运行当前后端

---

## 5. 数据库准备

### 5.1 创建数据库

登录 MySQL 后执行：

```sql
CREATE DATABASE lab1 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
```

### 5.2 本地敏感配置

进入：

- `backend/src/main/resources/`

将：

- `application-local.yml.example`

复制为：

- `application-local.yml`

然后按本机情况填写数据库密码，例如：

```yaml
spring:
  datasource:
    password: "你的MySQL密码"
```

说明：

- `application-local.yml` 已被 `.gitignore` 忽略，不要提交到仓库
- 如果本机 MySQL `root` 无密码，可以不创建该文件，直接使用默认配置

---

## 6. 启动方式

```bash
cd backend
mvn spring-boot:run
```

默认启动地址：

- `http://127.0.0.1:8081`

---

## 7. 开发配置说明

### 7.1 主配置文件

文件：

- `backend/src/main/resources/application.yml`

当前关键配置：

- 服务端口：`8081`
- 数据库地址：`jdbc:mysql://localhost:3306/lab1`
- 数据库用户名：`root`
- 默认数据库密码：空字符串
- JWT 密钥：`app.jwt.secret`
- JWT 过期时间：`app.jwt.expiration=86400000`

### 7.2 本地覆盖配置

文件：

- `backend/src/main/resources/application-local.yml`

适合放置：

- 数据库密码
- 本地端口覆盖
- 其他不希望提交到仓库的配置

例如修改端口：

```yaml
server:
  port: 8082
```

### 7.3 安全配置

相关文件：

- `src/main/java/com/example/lab1/config/SecurityConfig.java`
- `src/main/java/com/example/lab1/security/JwtFilter.java`
- `src/main/java/com/example/lab1/security/SecurityContextCurrentUserIdProvider.java`

当前行为：

- `/api/auth/register`、`/api/auth/login`、`POST /api/auth/logout` 放行
- **其余 `/api/**` 路径**（含 `/api/tasks/**`、`/api/teams/**`、`/api/my-tasks`、`/api/auth/me` 等）需要认证
- 浏览器侧 JWT 推荐使用登录接口返回的 **HttpOnly Cookie**（`access_token`，`Path=/api`）；`JwtFilter` 同时支持 `Authorization: Bearer` 供调试
- 未登录访问受保护接口时，返回 **401** 与统一 JSON 错误体（`code = 40100`）；已登录但 Spring Security 拒绝时 **403**（`code = 40300`）；业务异常见 `BusinessExceptionHttpStatusMapper`
- 当前用户 ID 从 JWT / `SecurityContext` 解析（`SecurityContextCurrentUserIdProvider`）；测试可使用 `mock-user` profile 替换 `CurrentUserIdProvider`

### 7.4 `mock-user` Profile 说明

文件：

- `src/main/java/com/example/lab1/security/MockCurrentUserIdProviderConfiguration.java`

当前 `mock-user` profile 仅用于替换 `CurrentUserIdProvider` 实现，便于特定开发/测试场景使用。它 **不会** 自动绕过 Spring Security 的认证要求。

常规联调时，不需要启用该 profile。

---

## 8. 常用命令

### 启动项目

```bash
cd backend
mvn spring-boot:run
```

### 运行测试

```bash
cd backend
mvn test
```

测试说明：

- 包含个人任务、团队任务、权限、仓储集成、依赖管理、生命周期、活动日志等用例。
- 代表性测试包括：
  - `TaskServiceImplTest`、`TaskServiceImplIntegrationTest`
  - `TeamTaskServiceImplTest`、`TeamTaskServiceImplIntegrationTest`
  - `PersonalTaskDependencyServiceImplTest`、`TeamTaskDependencyServiceImplTest`
  - `TeamLifecycleServiceImplTest`
  - `TeamTaskControllerWebTest`、`TeamLifecycleControllerWebTest`
  - `Lab3BackendTaskDependencyAcceptanceTest`
  - `BackendTaskDependencyGlobalSmokeTest`
- 部分集成测试使用**嵌入式 H2**（`pom.xml` 中 `test` 范围的 `h2` 依赖）；配置见 `src/test/resources/application-integrationtest.properties`。
- 运行 `mvn test`**不需要**本机 MySQL 已启动；**运行应用**仍需要 MySQL 与 `lab1` 库（或由 JPA `ddl-auto` 建表）。

### 仅编译

```bash
cd backend
mvn compile
```

---

## 9. 联调说明

当前前端开发代理默认指向：

- `http://localhost:8081`

对应文件：

- `frontend/vite.config.js`

因此如果你修改了后端端口，请同时同步前端代理配置。

---

## 10. Lab3 相关实现提示

- **依赖规则**：
  - 添加依赖前会校验作用域（个人 / 团队）是否一致
  - 会做环依赖检测
  - 将任务置为 `DONE` 前会校验全部前置任务已完成
- **生命周期规则**：
  - Owner 不能直接调用 `leave`
  - 转让所有权时目标用户必须是同团队 `Admin`
  - 解散团队前会先写活动日志，再依赖外键级联清理成员 / 任务 / 依赖 / 日志
- **统一异常映射**：
  - `GlobalExceptionHandler` 负责统一响应体
  - `BusinessExceptionHttpStatusMapper` 负责业务码到 HTTP 状态码的映射

---

## 11. Lab4 团队任务操作日志（成员 C）

### 11.1 已实现能力

| 类型 | 说明 |
|---|---|
| 写日志 | `TeamTaskServiceImpl`（CRUD）、`TeamTaskDependencyServiceImpl`（依赖）、`TeamLifecycleServiceImpl`（离队 unassign） |
| 读日志 | `TeamTaskLogController` → `TaskOperationLogServiceImpl.listTeamTaskLogs` |
| 权限 | 团队成员可读；非成员 `60301`；跨团队 task `60402` |

`TaskLogAction` 枚举：`TASK_CREATED`、`TASK_STATUS_CHANGED`、`TASK_UPDATED`、`TASK_ASSIGNEE_CHANGED`、`TASK_DELETED`、`TASK_DEPENDENCY_ADDED`、`TASK_DEPENDENCY_REMOVED`、`TASK_UNASSIGNED_BY_MEMBER_LEAVE`。

### 11.2 推荐测试命令

```bash
cd backend

# final 子集
mvn -Dtest=Lab4TeamTaskLogFinal*,TeamTaskLogController*,TeamLifecycleServiceImplTest,TeamTaskDependencyServiceImplTest test

# v1 冒烟
mvn -Dtest=Lab4TeamTaskLogV1SmokeTest test

# 全量回归
mvn test
```

契约与边界约定见 `docs/api.md` §Lab4、`docs/database.md` §15.2、`docs/lab4_dev_plan.md` §8.4。

---

## 12. 常见问题

### 12.1 启动时报 Java 版本过低

请确认：

- `java -version`
- `mvn -version`

都指向 JDK 17。

### 12.2 启动时报数据库连接失败

请检查：

- MySQL 是否已启动
- `lab1` 数据库是否已创建
- `application-local.yml` 中密码是否正确

### 12.3 前端能打开但接口都失败

通常表示后端未成功启动，或前端代理目标端口与后端实际端口不一致。
