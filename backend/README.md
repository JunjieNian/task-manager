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
│  ├─ application-local.yml.example  # 复制为 application-local.yml 填写本机密码（后者不入库）
│  └─ schema.sql
└─ pom.xml
```

## 5. 本地启动

**前置条件**

1. JDK 17+
2. Maven 3.6.3+（本工程未包含 `mvnw`，需本地安装）
3. MySQL 8，创建数据库：
   ```sql
   CREATE DATABASE lab1 DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
   ```
4. **配置本机数据库密码（推荐，避免把密码提交到远程仓库）**
   - 进入目录 `backend/src/main/resources/`
   - 将 `application-local.yml.example` **复制一份**，改名为 **`application-local.yml`**
   - 编辑 `application-local.yml`，把其中的 `REPLACE_WITH_YOUR_MYSQL_ROOT_PASSWORD` 换成你本机的 MySQL `root` 密码（若密码含特殊字符，请用英文双引号包住整段密码）
   - `application-local.yml` 已写入仓库根目录的 `.gitignore`，**请勿**将其 `git add` 进远程仓库
   - 若本地 `root` **未设置密码**，可跳过本步：`application.yml` 中默认 `password: ""` 即可连接

**启动命令**

```bash
# 进入后端目录
cd backend

# 首次运行会下载依赖，需要保持网络畅通，耐心等待
mvn spring-boot:run
```

服务启动后默认监听 `http://localhost:8081`（`application.yml` 中 `server.port`，避免与本机 Apache 等占用 8080 冲突；仍冲突时可改为 8082 或在 `application-local.yml` 中覆盖 `server.port`）。

> **注意：** 当前 `SecurityConfig` 为便于联调对请求放行；待 Member A 完成 `feature/backend-auth` 并接入 JWT 后，应收紧 `/api/tasks/**` 等路径的鉴权策略。

> `spring.jpa.hibernate.ddl-auto=update` 会在启动时自动同步表结构，开发阶段无需手动执行 SQL。

---

## 6. 分工说明

### Member A — `feature/backend-auth`

负责认证模块，需填充以下文件：

| 文件 | 需完成的内容 |
|------|-------------|
| `security/JwtUtil.java` | JWT 生成、解析、校验工具类；读取 `app.jwt.secret` 和 `app.jwt.expiration` |
| `security/JwtFilter.java` | `OncePerRequestFilter`，从请求头提取 token，校验后写入 `SecurityContext` |
| `security/UserDetailsServiceImpl.java` | 实现 `UserDetailsService`，根据 username 从数据库加载用户 |
| `config/SecurityConfig.java` | 配置放行路径（`/api/auth/**`）、注册 `JwtFilter`、声明 `BCryptPasswordEncoder` Bean |
| `repository/UserRepository.java` | 继承 `JpaRepository<User, Long>`，提供 `findByUsername` |
| `service/AuthService.java` | 定义 `register` / `login` 接口 |
| `service/impl/AuthServiceImpl.java` | 实现注册（BCrypt 加密）、登录（校验密码、签发 JWT）、`/me` 逻辑 |
| `controller/AuthController.java` | `POST /api/auth/register`、`POST /api/auth/login`、`GET /api/auth/me` |
| `dto/RegisterRequest.java` | 注册请求体，含字段校验注解 |
| `dto/LoginRequest.java` | 登录请求体 |
| `dto/LoginResponse.java` | 登录响应，含 token、tokenType、user |
| `dto/UserVO.java` | 用户视图对象，只暴露 id 和 username |
| `exception/GlobalExceptionHandler.java` | `@RestControllerAdvice`，统一处理参数校验异常、业务异常，返回 `Result` |

---

### Member B — `feature/backend-task`

负责任务模块，需填充以下文件：

| 文件 | 需完成的内容 |
|------|-------------|
| `repository/TaskRepository.java` | 继承 `JpaRepository<Task, Long>`，提供按 `userId` 分页/筛选查询方法 |
| `service/TaskService.java` | 定义任务 CRUD 接口 |
| `service/impl/TaskServiceImpl.java` | 实现列表（分页+筛选）、详情（校验归属）、创建、更新、删除逻辑 |
| `controller/TaskController.java` | `GET/POST /api/tasks`、`GET/PUT/DELETE /api/tasks/{id}` |
| `dto/TaskRequest.java` | 创建/更新任务请求体，含字段校验注解 |
| `dto/TaskVO.java` | 任务视图对象，字段格式与 api.md 4.2 节一致 |
| `dto/PageResult.java` | 分页响应包装，含 list、total、page、pageSize |