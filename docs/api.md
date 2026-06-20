# API 接口设计文档

## 1. 文档说明

### 1.1 项目背景
本项目为软件工程课程 Lab1 起点的**前后端分离**任务管理系统；仓库在 Lab1 基础上已增量扩展 **Lab2**（团队协作、团队任务等），本文档随代码一并维护。

**Lab1 已实现：**

- 用户注册、登录、登录状态维护（JWT）
- **个人任务**的创建、查看、修改、删除（`tasks` 表，用户间数据隔离）

**Lab2 已在当前后端落地（见下文 §6.6、§6.6.6）：**

- 团队任务 CRUD + 负责人仅改状态（`/api/teams/{teamId}/tasks/**`）
- 跨团队「我的任务」只读列表（`GET /api/my-tasks`）

**Lab2 路由已挂载、业务仍为占位（调用将触发未实现异常，见 §6.5.1）：**

- 团队创建、成员管理等（`/api/teams` 下除 `.../tasks/**` 以外的路径，`TeamController` / `TeamServiceImpl` 仍为 `TODO: Lab2`）

### 1.2 文档目标
本文档用于统一前后端接口约定，明确：

- 接口路径
- 请求方法
- 请求参数
- 响应格式
- 错误码
- 字段约束
- 鉴权规则

### 1.3 接口范围
本文档 **按章节** 描述当前仓库中**已实现或已约定**的接口：

| 章节 | 内容 |
|---|---|
| §5 起（认证） | 注册、登录、当前用户 |
| §6.1～§6.5 | **个人任务**（`/api/tasks`） |
| §6.5.1 | **团队与成员**路由占位说明（非 `.../tasks/**`） |
| §6.6～§6.6.5 | **团队任务**（`/api/teams/{teamId}/tasks/**`） |
| §6.6.6 | **我的任务**（`GET /api/my-tasks`，团队任务 assignee 聚合） |

以下能力**尚未在本文档与后端中作为完整产品功能提供**（可参见 `docs/lab2_dev_plan.md` 规划）：

- 评论、任务依赖图、操作日志查询
- 除已文档化的团队/任务权限外的更细粒度权限模型

---

## 2. 基本约定

### 2.1 Base URL
统一以前缀 `/api` 作为接口根路径。

示例：

- `/api/auth/register`
- `/api/tasks`

### 2.2 数据格式
- 请求体与响应体均使用 `application/json`
- 字符编码统一为 `UTF-8`

### 2.3 时间格式
本项目统一使用字符串格式：

`yyyy-MM-dd HH:mm:ss`

示例：

`2026-03-26 20:00:00`

### 2.4 鉴权方式
采用 JWT 方案。

- **浏览器（推荐）**：登录成功后，服务端通过 **`Set-Cookie`** 下发 **HttpOnly** Cookie（名称 `access_token`，`Path=/api`），后续同站请求 **`/api/**`** 由浏览器自动携带；**不得**将 JWT 写入 `localStorage` / `sessionStorage`（见安全规范 G.WST.01）。
- **API 客户端 / 调试**：可在请求头中携带 `Authorization: Bearer <token>`，与 Cookie 二选一即可（过滤器优先读取 `Authorization`）。

### 2.5 统一响应格式
所有接口统一返回如下 JSON 结构：

```json
{
  "code": 0,
  "message": "success",
  "data": {}
}
```

字段说明：

| 字段 | 类型 | 说明 |
|---|---|---|
| code | number | 业务状态码，`0` 表示成功 |
| message | string | 响应信息 |
| data | object / array / null | 响应数据 |

### 2.6 HTTP 状态码约定
建议后端同时使用合理的 HTTP 状态码：

| HTTP 状态码 | 含义 |
|---|---|
| 200 | 请求成功 |
| 201 | 创建成功，可选 |
| 400 | 请求参数错误 |
| 401 | 未登录或 token 无效 |
| 403 | 无权限 |
| 404 | 资源不存在 |
| 409 | 资源冲突 |
| 500 | 服务器内部错误 |

**业务异常（`BusinessException`）**：除响应体中的 `code` 外，服务端对业务失败会设置**与语义一致的 HTTP 状态码**（由 `BusinessExceptionHttpStatusMapper` 映射），例如：`40000`→400、`40400` / `60402`→404、`60301` / `60302` / `60304`→403、`60403`→400、`60901`→409。成功时仍为 **200**，响应体仍为 §2.5 的 `Result` 结构。

---

## 3. 业务错误码约定

| code | 含义 | 说明 |
|---|---|---|
| 0 | 成功 | 请求处理成功 |
| 40000 | 参数错误 | 请求参数格式错误或缺失 |
| 40100 | 未认证 | 未登录、token 缺失、token 无效或已过期 |
| 40300 | 无权限 | 当前用户无权执行该操作 |
| 40400 | 资源不存在 | 用户或任务不存在 |
| 40900 | 资源冲突 | 例如用户名重复 |
| 50000 | 服务器内部错误 | 未预期异常 |

### 3.1 统一错误响应示例
```json
{
  "code": 40000,
  "message": "参数校验失败",
  "data": {
    "username": "用户名只能包含字母、数字、下划线，长度为4到20",
    "password": "密码长度不少于6位，且必须同时包含字母和数字"
  }
}
```

### 3.2 认证失败示例
```json
{
  "code": 40100,
  "message": "用户名或密码错误",
  "data": null
}
```

### 3.3 资源不存在示例
```json
{
  "code": 40400,
  "message": "任务不存在",
  "data": null
}
```

### 3.4 Lab2 扩展业务错误码（团队相关）

| code | 含义 | 说明 |
|---|---|---|
| 60301 | 不是团队成员 | 无权访问该团队资源 |
| 60302 | 需要 Admin 或 Owner | 写操作（创建/完整更新/删除团队任务等） |
| 60303 | 需要 Owner | 仅负责人可执行的操作 |
| 60304 | 非任务负责人 | 仅状态 PATCH 等场景 |
| 60401 | 团队不存在 | 团队主键无效 |
| 60402 | 团队任务不存在 | `taskId` 与 `teamId` 不匹配或记录不存在 |
| 60403 | 指派对象不是该团队成员 | 创建/更新时 `assigneeId` 非空但不在该团队 |
| 60901 | 已是团队成员 | 重复添加成员 |

---

## 4. 数据模型说明

## 4.1 用户对象 User
```json
{
  "id": 1,
  "username": "test_user"
}
```

字段说明：

| 字段 | 类型 | 说明 |
|---|---|---|
| id | number | 用户 ID |
| username | string | 用户名 |

---

## 4.2 任务对象 Task
```json
{
  "id": 1,
  "title": "完成接口设计",
  "description": "确定注册登录与任务 CRUD 接口",
  "status": "TODO",
  "priority": "HIGH",
  "dueAt": "2026-03-26 20:00:00",
  "createdAt": "2026-03-20 10:00:00",
  "updatedAt": "2026-03-20 10:00:00"
}
```

字段说明：

| 字段 | 类型 | 说明 |
|---|---|---|
| id | number | 任务 ID |
| title | string | 任务标题 |
| description | string | 任务描述，可为空 |
| status | string | 任务状态 |
| priority | string | 任务优先级 |
| dueAt | string | 截止时间 |
| createdAt | string | 创建时间 |
| updatedAt | string | 更新时间 |

---

## 4.3 枚举约定

### 任务状态 status
| 值 | 含义 |
|---|---|
| TODO | 待处理 |
| IN_PROGRESS | 进行中 |
| DONE | 已完成 |

### 任务优先级 priority
| 值 | 含义 |
|---|---|
| LOW | 低 |
| MEDIUM | 中 |
| HIGH | 高 |

---

## 5. 认证接口

## 5.1 用户注册

### 接口说明
创建新用户账号。

### 请求信息
- 方法：`POST`
- 路径：`/api/auth/register`
- 是否需要认证：否

### 请求头
```http
Content-Type: application/json
```

### 请求体
```json
{
  "username": "test_user",
  "password": "abc123"
}
```

### 请求参数说明

| 字段 | 类型 | 是否必填 | 约束 | 说明 |
|---|---|---|---|---|
| username | string | 是 | 4~20 位，只允许字母、数字、下划线 | 用户名 |
| password | string | 是 | 至少 6 位，且必须同时包含字母和数字 | 密码 |

### 参数校验规则
- 用户名不能为空
- 用户名长度必须在 4 到 20 之间
- 用户名只允许使用字母、数字、下划线
- 用户名必须唯一
- 密码不能为空
- 密码长度不能少于 6 位
- 密码必须同时包含至少一个字母和一个数字

### 成功响应
```json
{
  "code": 0,
  "message": "注册成功",
  "data": {
    "userId": 1,
    "username": "test_user"
  }
}
```

### 失败场景

#### 用户名重复
```json
{
  "code": 40900,
  "message": "用户名已存在",
  "data": null
}
```

#### 参数不合法
```json
{
  "code": 40000,
  "message": "参数校验失败",
  "data": {
    "username": "用户名只能包含字母、数字、下划线，长度为4到20"
  }
}
```

---

## 5.2 用户登录

### 接口说明
使用用户名和密码登录。成功后 JWT **不放在响应体 JSON 中**，而通过 **`Set-Cookie`**（HttpOnly、`Path=/api`）下发；响应体 `data` 仅包含 `tokenType` 与 `user` 信息。

### 请求信息
- 方法：`POST`
- 路径：`/api/auth/login`
- 是否需要认证：否

### 请求头
```http
Content-Type: application/json
```

### 请求体
```json
{
  "username": "test_user",
  "password": "abc123"
}
```

### 请求参数说明

| 字段 | 类型 | 是否必填 | 说明 |
|---|---|---|---|
| username | string | 是 | 用户名 |
| password | string | 是 | 密码 |

### 成功响应
HTTP 响应头包含 `Set-Cookie: access_token=...`（属性含 `HttpOnly`、`Path=/api`、`SameSite=Lax`；HTTPS 环境下可含 `Secure`）。

响应体示例：

```json
{
  "code": 0,
  "message": "登录成功",
  "data": {
    "tokenType": "Bearer",
    "user": {
      "id": 1,
      "username": "test_user"
    }
  }
}
```

### 响应字段说明

| 字段 | 类型 | 说明 |
|---|---|---|
| tokenType | string | 固定为 `Bearer`（表示鉴权方式；令牌本体仅在 Cookie 中） |
| user | object | 当前登录用户信息 |

### 失败场景
#### 用户名或密码错误
```json
{
  "code": 40100,
  "message": "用户名或密码错误",
  "data": null
}
```

---

## 5.3 获取当前登录用户信息

### 接口说明
用于页面刷新后恢复登录状态：浏览器应 **携带 Cookie**（`withCredentials` / 同源 Cookie）；服务端校验 JWT 后返回当前用户。

### 请求信息
- 方法：`GET`
- 路径：`/api/auth/me`
- 是否需要认证：是

### 请求头（任选其一）
- 浏览器：依赖 **Cookie** `access_token`（自动携带，无需手写请求头）。
- 或：`Authorization: Bearer <token>`（与 Cookie 二选一即可）。

### 请求参数
无

### 成功响应
```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 1,
    "username": "test_user"
  }
}
```

### 失败场景
#### 未登录或 token 无效
```json
{
  "code": 40100,
  "message": "未登录或登录状态已失效",
  "data": null
}
```

---

## 5.4 用户登出

### 接口说明
清除服务端下发的访问令牌 Cookie，使后续请求不再携带有效 JWT。

### 请求信息
- 方法：`POST`
- 路径：`/api/auth/logout`
- 是否需要认证：否（允许未携带有效 Cookie 时调用，用于幂等清除）

### 成功响应
响应头通过 `Set-Cookie` 将 `access_token` 置空并使 Cookie 失效；响应体为统一 `Result` 成功结构。

### 前端配合
清除本地展示用用户信息，跳转登录页。若后续扩展服务端 token 黑名单，可在此接口中追加逻辑。

---

## 6. 任务接口

## 6.1 获取任务列表

### 接口说明
查询当前登录用户自己的任务列表。

### 请求信息
- 方法：`GET`
- 路径：`/api/tasks`
- 是否需要认证：是

### 请求头
```http
Authorization: Bearer <token>
```

### 查询参数

| 参数名 | 类型 | 是否必填 | 默认值 | 说明 |
|---|---|---|---|---|
| page | number | 否 | 1 | 页码，从 1 开始；小于 1 时返回参数错误 |
| pageSize | number | 否 | 10 | 每页条数，须在 **1～50**（含）；超出范围时返回参数错误 |
| status | string | 否 | 无 | 按任务状态精确筛选（`TODO` / `IN_PROGRESS` / `DONE`） |
| priority | string | 否 | 无 | 按优先级精确筛选（`LOW` / `MEDIUM` / `HIGH`） |
| keyword | string | 否 | 无 | 按标题检索，见下文「标题关键字 keyword」 |

### 请求示例
```http
GET /api/tasks?page=1&pageSize=10&status=TODO&priority=HIGH&keyword=接口
Authorization: Bearer <token>
```

### 成功响应
```json
{
  "code": 0,
  "message": "success",
  "data": {
    "list": [
      {
        "id": 1,
        "title": "完成接口设计",
        "description": "确定注册登录与任务接口",
        "status": "TODO",
        "priority": "HIGH",
        "dueAt": "2026-03-26 20:00:00",
        "createdAt": "2026-03-20 10:00:00",
        "updatedAt": "2026-03-20 10:00:00"
      },
      {
        "id": 2,
        "title": "完成前端页面",
        "description": "实现登录页与任务列表页",
        "status": "IN_PROGRESS",
        "priority": "MEDIUM",
        "dueAt": "2026-03-28 18:00:00",
        "createdAt": "2026-03-21 09:00:00",
        "updatedAt": "2026-03-21 14:20:00"
      }
    ],
    "total": 2,
    "page": 1,
    "pageSize": 10
  }
}
```

### 响应字段说明

| 字段 | 类型 | 说明 |
|---|---|---|
| list | array | 当前页任务列表 |
| total | number | 满足条件的总条数 |
| page | number | 当前页码 |
| pageSize | number | 每页条数 |

### 标题关键字 keyword

- 对关键字做**首尾空白**去除；若去除后为空，则**不按标题过滤**（与其它筛选条件组合时仍生效）。
- 匹配规则为**按字符顺序的子序列**（不要求相邻）：标题中须能按顺序出现关键字中的每一个非空白字符，中间可夹其它字符。  
  - 示例：关键字 `数分` 可命中标题「**数学分析**」；关键字 `接口` 可命中「完成**接口**设计」。
- 关键字中的 SQL 通配符含义字符（如 `%`、`_`、`\`）在后端会按字面量处理，不作为通配符。

### 列表默认排序（无请求参数控制）

列表**不提供**排序字段参数，由后端固定如下顺序（与实现一致）：

1. **状态**：`IN_PROGRESS`（进行中）优先，其次 `TODO`，最后 `DONE`（已完成整体靠后）。
2. **截止时间 `dueAt`**：升序（越早越靠前）。
3. **优先级 `priority`**：在状态与截止时间均相同时，`HIGH` > `MEDIUM` > `LOW`。
4. **更新时间 `updatedAt`**：仍相同时，降序（越新越靠前）。

分页在以上全量排序结果上截取当前页。

### 说明
- 仅返回当前登录用户的任务
- 不允许通过传入 `userId` 查询其他用户任务
- 即使前端第一版没有做完整分页 UI，后端仍保留分页能力，便于后续扩展

---

## 6.2 获取任务详情

### 接口说明
查询当前登录用户某个任务的详细信息。

### 请求信息
- 方法：`GET`
- 路径：`/api/tasks/{id}`
- 是否需要认证：是

### 路径参数

| 参数名 | 类型 | 是否必填 | 说明 |
|---|---|---|---|
| id | number | 是 | 任务 ID |

### 请求示例
```http
GET /api/tasks/1
Authorization: Bearer <token>
```

### 成功响应
```json
{
  "code": 0,
  "message": "success",
  "data": {
    "id": 1,
    "title": "完成接口设计",
    "description": "确定注册登录与任务接口",
    "status": "TODO",
    "priority": "HIGH",
    "dueAt": "2026-03-26 20:00:00",
    "createdAt": "2026-03-20 10:00:00",
    "updatedAt": "2026-03-20 10:00:00"
  }
}
```

### 失败场景
#### 任务不存在
```json
{
  "code": 40400,
  "message": "任务不存在",
  "data": null
}
```

### 安全说明
若任务存在但不属于当前用户，也统一返回：

```json
{
  "code": 40400,
  "message": "任务不存在",
  "data": null
}
```

这样可以避免暴露其他用户任务信息。

---

## 6.3 创建任务

### 接口说明
创建一条新的个人任务。

### 请求信息
- 方法：`POST`
- 路径：`/api/tasks`
- 是否需要认证：是

### 请求头
```http
Authorization: Bearer <token>
Content-Type: application/json
```

### 请求体
```json
{
  "title": "完成前端页面",
  "description": "实现登录页和任务列表页",
  "status": "TODO",
  "priority": "MEDIUM",
  "dueAt": "2026-03-26 20:00:00"
}
```

### 请求参数说明

| 字段 | 类型 | 是否必填 | 约束 | 说明 |
|---|---|---|---|---|
| title | string | 是 | 1~100 字符 | 任务标题 |
| description | string | 否 | 最长 2000 字符 | 任务描述 |
| status | string | 是 | 枚举值 | 任务状态 |
| priority | string | 是 | 枚举值 | 任务优先级 |
| dueAt | string | 是 | 时间格式正确 | 截止时间 |

### 参数校验规则
- `title` 不能为空
- `title` 长度不得超过 100
- `description` 长度不得超过 2000
- `status` 仅允许 `TODO`、`IN_PROGRESS`、`DONE`
- `priority` 仅允许 `LOW`、`MEDIUM`、`HIGH`
- `dueAt` 必须符合时间格式
- 前端或后端都不允许传入 `userId`

### 成功响应
```json
{
  "code": 0,
  "message": "创建成功",
  "data": {
    "id": 3
  }
}
```

### 失败场景
#### 参数错误
```json
{
  "code": 40000,
  "message": "参数校验失败",
  "data": {
    "title": "任务标题不能为空"
  }
}
```

---

## 6.4 更新任务

### 接口说明
更新当前登录用户已有任务的信息。

### 请求信息
- 方法：`PUT`
- 路径：`/api/tasks/{id}`
- 是否需要认证：是

### 路径参数

| 参数名 | 类型 | 是否必填 | 说明 |
|---|---|---|---|
| id | number | 是 | 任务 ID |

### 请求头
```http
Authorization: Bearer <token>
Content-Type: application/json
```

### 请求体
```json
{
  "title": "完成前端页面",
  "description": "实现登录页、注册页和任务列表页",
  "status": "IN_PROGRESS",
  "priority": "HIGH",
  "dueAt": "2026-03-26 22:00:00"
}
```

### 请求参数说明
与创建任务接口保持一致。

### 成功响应
```json
{
  "code": 0,
  "message": "更新成功",
  "data": null
}
```

### 失败场景
#### 任务不存在
```json
{
  "code": 40400,
  "message": "任务不存在",
  "data": null
}
```

#### 参数错误
```json
{
  "code": 40000,
  "message": "参数校验失败",
  "data": {
    "priority": "优先级不合法"
  }
}
```

### 说明
- 只允许修改当前登录用户自己的任务
- 不允许通过请求体修改任务归属用户

---

## 6.5 删除任务

### 接口说明
删除当前登录用户自己的任务。

### 请求信息
- 方法：`DELETE`
- 路径：`/api/tasks/{id}`
- 是否需要认证：是

### 路径参数

| 参数名 | 类型 | 是否必填 | 说明 |
|---|---|---|---|
| id | number | 是 | 任务 ID |

### 请求头
```http
Authorization: Bearer <token>
```

### 成功响应
```json
{
  "code": 0,
  "message": "删除成功",
  "data": null
}
```

### 失败场景
```json
{
  "code": 40400,
  "message": "任务不存在",
  "data": null
}
```

### 说明
- 只允许删除当前登录用户自己的任务
- 若任务不存在或不属于当前用户，统一返回“任务不存在”

---

## 6.5.1 团队与成员管理（Lab2，占位说明）

以下路径由 `TeamController` 暴露，**需登录**（与 `SecurityConfig` 一致：`/api/auth/register`、`/api/auth/login` 除外均要求已认证），但当前仓库中 **`TeamServiceImpl` 尚未实现业务**，方法体仍为 `TODO: Lab2`，请求将失败（通常由全局异常处理为 **HTTP 500**，`code = 50000`）。

| 方法 | 路径 | 预期角色（见 `docs/lab2_dev_plan.md`） |
|---|---|---|
| GET | `/api/teams` | 登录用户 |
| POST | `/api/teams` | 登录用户 |
| GET | `/api/teams/{teamId}` | 团队成员 |
| GET | `/api/teams/{teamId}/members` | 团队成员 |
| POST | `/api/teams/{teamId}/members` | Owner |
| PUT | `/api/teams/{teamId}/members/{userId}/role` | Owner |

**与 §6.6 的关系**：**团队任务**（`/api/teams/{teamId}/tasks/**`）已在 `TeamTaskServiceImpl` 中实现；仅依赖上表接口**创建团队、拉人**时，需待成员 B 完成 `TeamServiceImpl` 或通过数据库/联调脚本准备 `teams` / `team_members` 数据后再测团队任务。

---

## 6.6 团队任务（Lab2）

路径前缀均为 `/api/teams/{teamId}/tasks`，需登录。实现类为 `TeamTaskController`、`TeamTaskServiceImpl`；数据表见 `docs/database.md` **§13**（`team_tasks`）。

### 6.6.1 列表与详情

#### 团队任务列表

- 方法：`GET`
- 路径：`/api/teams/{teamId}/tasks`
- 是否需要认证：是
- **排序**：结果按 **`dueAt` 升序**，同截止时间再按 **`id` 升序**（稳定顺序；对应 `TeamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc`）。
- 须为团队成员，否则 `code = 60301`。

成功时 `data` 为 `TeamTaskVO` 数组（`message` 可为 `"success"`）。

#### 团队任务详情

- 方法：`GET`
- 路径：`/api/teams/{teamId}/tasks/{taskId}`
- 是否需要认证：是
- 任务查询使用 **`taskId` + `teamId` 联合条件**（`findByIdAndTeamId`）。路径中的 `taskId` 不属于该 `teamId`、或记录不存在时，统一 `code = 60402`（避免仅用数字 id 误访问其他团队任务）；非团队成员 `code = 60301`。

#### `TeamTaskVO` 展示名字段（列表与详情均返回）

为减少前端再查用户表，服务端在 `TeamTaskServiceImpl` 中批量查询 `UserRepository` 并填充：

| 字段 | 类型 | 说明 |
|---|---|---|
| creatorName | string \| null | 创建人用户名；用户表无对应行时为 `null` |
| assigneeName | string \| null | 负责人用户名；未指派或用户表无对应行时为 `null` |
| assigneeLeftTeam | boolean | 负责人是否已离队；用于展示「负责人 xxx（已离队）」 |

其余字段与任务实体一致（含 `creatorId`、`assigneeId` 等）。**响应 JSON 时间**：`dueAt`、`createdAt`、`updatedAt` 为 **`yyyy-MM-dd HH:mm:ss`**（与 §2.3 及 `TeamTaskVO` 上 `@JsonFormat` 一致）。

---

**写操作**（创建、完整更新、删除）需当前用户在该团队为 **Admin 或 Owner**（否则 `code = 60302`）。

### 6.6.2 创建团队任务

- 方法：`POST`
- 路径：`/api/teams/{teamId}/tasks`
- 是否需要认证：是

### 请求体（`TeamTaskRequest`）

校验注解与实现一致（`@NotBlank` / `@NotNull` / `@Size` 等）。

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| title | string | 是 | 标题，1～100 字符 |
| description | string | 否 | 描述，≤2000 字符 |
| status | string | 是 | `TODO` / `IN_PROGRESS` / `DONE` |
| priority | string | 是 | `LOW` / `MEDIUM` / `HIGH` |
| dueAt | string | 是 | 日期时间字符串；与全局 `spring.jackson.date-format`（默认 `yyyy-MM-dd HH:mm:ss`，见 `application.yml` / `JacksonConfig`）一致。文档与联调示例中亦使用 `2026-06-01T12:00:00` 形式 |
| assigneeId | number | 否 | 负责人用户 ID；不传或 `null` 表示不指派；若指定则须存在 `team_members(team_id, user_id)` 对应记录（否则 `code = 60403`） |

### 成功响应

服务端将 **`creatorId` 设为当前登录用户**、`teamId` 设为路径参数，并返回新任务主键：

```json
{
  "code": 0,
  "message": "创建成功",
  "data": { "id": 1 }
}
```

### 6.6.3 完整更新团队任务

- 方法：`PUT`
- 路径：`/api/teams/{teamId}/tasks/{taskId}`
- 是否需要认证：是

请求体同 6.6.2（`TeamTaskRequest`）。为**全量覆盖**：`assigneeId` 可为 `null` 以取消指派（此时不校验成员表）。`assigneeId` 非空时规则同创建。任务不存在或不在该团队下时 `code = 60402`。

### 成功响应

```json
{
  "code": 0,
  "message": "更新成功",
  "data": null
}
```

### 6.6.4 删除团队任务

- 方法：`DELETE`
- 路径：`/api/teams/{teamId}/tasks/{taskId}`
- 是否需要认证：是

不存在时 `code = 60402`。

### 成功响应

```json
{
  "code": 0,
  "message": "删除成功",
  "data": null
}
```

### 6.6.5 仅更新任务状态（Member，且须为任务负责人）

- 方法：`PATCH`
- 路径：`/api/teams/{teamId}/tasks/{taskId}/status`
- 是否需要认证：是

与 **6.6.3 `PUT` 完整更新** 为**两个独立入口**：本接口**只接受 `status`**，不得用于修改标题、描述、优先级、截止时间、负责人等字段（那些仅能通过 Admin/Owner 的 `PUT` 修改）。

### 请求体（`UpdateTeamTaskStatusRequest`）

| 字段 | 类型 | 必填 | 说明 |
|---|---|---|---|
| status | string | 是 | `TODO` / `IN_PROGRESS` / `DONE` |

### 权限与错误码

- 须为团队成员，否则 `code = 60301`
- 须为当前任务的 **负责人**（`assignee_id` 等于当前用户；由 `TeamPermissionService.requireTaskAssignee` 校验）。**未指派**（`assignee_id` 为空）或非负责人时 `code = 60304`
- 任务不存在或不属于该团队时 `code = 60402`

HTTP 状态码与 `BusinessExceptionHttpStatusMapper` 一致（如 `60301`/`60302`/`60304`→403，`60402`→404，`60403`→400），见 §2.6。

### 成功响应

```json
{
  "code": 0,
  "message": "状态更新成功",
  "data": null
}
```

### 6.6.6 我的任务（跨团队聚合）

- 方法：`GET`
- 路径：`/api/my-tasks`
- 是否需要认证：是
- **数据范围**：仅包含 `team_tasks.assignee_id` 等于**当前用户**的记录。创建/更新团队任务时在请求体中正确设置 `assigneeId` 后，被指派的成员即可在本接口看到对应任务（见 **6.6.2 / 6.6.3**）。
- **排序**：按 `dueAt` 升序，同截止时间再按任务 `id` 升序。
- 成功时 `data` 为 `MyTaskItemVO` 数组；无指派任务时为空数组。

#### `MyTaskItemVO`

| 字段 | 类型 | 说明 |
|---|---|---|
| taskId | number | 团队任务主键 |
| teamId | number | 来源团队 id |
| teamName | string \| null | 团队名称；团队记录不存在时为 `null` |
| title | string | 标题 |
| status | string | `TODO` / `IN_PROGRESS` / `DONE` |
| priority | string | `LOW` / `MEDIUM` / `HIGH` |
| dueAt | string | `yyyy-MM-dd HH:mm:ss` |

```json
{
  "code": 0,
  "message": "success",
  "data": [
    {
      "taskId": 1,
      "teamId": 100,
      "teamName": "示例团队",
      "title": "任务标题",
      "status": "TODO",
      "priority": "MEDIUM",
      "dueAt": "2026-06-01 12:00:00"
    }
  ]
}
```

---

## 7. 接口鉴权规则汇总

| 接口 | 是否需要登录 |
|---|---|
| POST /api/auth/register | 否 |
| POST /api/auth/login | 否 |
| POST /api/auth/logout | 否 |
| GET /api/auth/me | 是 |
| GET /api/tasks | 是 |
| GET /api/tasks/{id} | 是 |
| POST /api/tasks | 是 |
| PUT /api/tasks/{id} | 是 |
| DELETE /api/tasks/{id} | 是 |
| GET /api/my-tasks | 是 |
| GET /api/teams | 是（业务见 §6.5.1，当前占位） |
| POST /api/teams | 是（业务见 §6.5.1，当前占位） |
| GET /api/teams/{teamId} | 是（业务见 §6.5.1，当前占位） |
| GET /api/teams/{teamId}/members | 是（业务见 §6.5.1，当前占位） |
| POST /api/teams/{teamId}/members | 是（业务见 §6.5.1，当前占位） |
| PUT /api/teams/{teamId}/members/{userId}/role | 是（业务见 §6.5.1，当前占位） |
| GET /api/teams/{teamId}/tasks | 是 |
| GET /api/teams/{teamId}/tasks/{taskId} | 是 |
| POST /api/teams/{teamId}/tasks | 是（Admin/Owner） |
| PUT /api/teams/{teamId}/tasks/{taskId} | 是（Admin/Owner） |
| PATCH /api/teams/{teamId}/tasks/{taskId}/status | 是（负责人 Member） |
| DELETE /api/teams/{teamId}/tasks/{taskId} | 是（Admin/Owner） |

---

## 8. 前后端交互约定

### 8.1 登录状态维护
登录成功后：

- 前端保存 `token`
- 前端后续请求自动在请求头中携带 `Authorization`
- 页面刷新后，前端调用 `/api/auth/me` 恢复当前用户状态
- 若 `token` 无效，则前端清空本地登录状态并跳转登录页

### 8.2 用户隔离与团队权限

- **个人任务**（`/api/tasks`）：必须基于**当前登录用户**查询与修改；禁止依赖前端传入的 `userId` 作为权限依据（见各接口实现）。
- **团队与团队任务**（`/api/teams/**`）：当前用户身份仍来自 JWT；团队资源权限由服务端按 `team_members` 与 `TeamPermissionService` 校验（详见 §6.5.1、§6.6）。

### 8.3 错误提示
前端需根据接口返回的 `code` 和 `message` 做合理提示：

- 用户名重复时提示用户重新输入
- 登录失败时提示用户名或密码错误
- token 失效时跳回登录页
- 参数校验失败时在表单对应字段附近展示提示

---

## 9. 示例调用流程

## 9.1 注册并登录
1. 调用 `POST /api/auth/register`
2. 注册成功后，调用 `POST /api/auth/login`
3. 保存返回的 `token`
4. 跳转到任务列表页

## 9.2 刷新页面恢复登录状态
1. 前端读取本地 `token`
2. 调用 `GET /api/auth/me`
3. 若成功，恢复当前用户信息
4. 若失败，清除本地 token 并跳转登录页

## 9.3 创建并查看任务
1. 调用 `POST /api/tasks` 创建任务
2. 调用 `GET /api/tasks` 查看列表
3. 点击某条任务后调用 `GET /api/tasks/{id}` 查看详情

---

## 10. 测试用例建议

### 10.1 注册接口
- 用户名合法，密码合法，注册成功
- 用户名重复，注册失败
- 用户名格式非法，注册失败
- 密码不含数字，注册失败
- 密码不含字母，注册失败
- 密码长度小于 6，注册失败

### 10.2 登录接口
- 正确用户名和密码，登录成功
- 用户名不存在，登录失败
- 密码错误，登录失败

### 10.3 任务接口
- 未登录访问任务接口，应返回 40100
- 登录用户创建任务成功
- 用户只能看到自己的任务
- 用户不能查看其他用户任务
- 用户不能修改其他用户任务
- 用户不能删除其他用户任务
- 标题为空时创建失败
- 状态不合法时更新失败
- 列表：`page` 小于 1 或 `pageSize` 不在 1～50 时返回参数错误
- 列表：`keyword` 为顺序子序列匹配（如「数分」命中「数学分析」）；默认排序为进行中优先、按截止时间与优先级等规则（见 §6.1）

---

## 11. 后续可扩展方向
在**当前已实现**（个人任务 + 团队任务 API + 我的任务聚合 + 团队/成员路由占位）基础上，仍可扩展例如：

- **团队与成员**：完成 §6.5.1 所列接口的业务实现（取代占位）
- 个人任务侧：**跨用户指派**（当前个人任务仅归属 `user_id`）
- 任务依赖、评论、操作日志
- 由请求参数指定排序字段/顺序、全文检索、批量操作等（个人任务列表当前为固定排序与标题关键字子序列匹配，见 §6.1）

---

## 12. 附录：接口一览表

| 模块 | 方法 | 路径 | 说明 |
|---|---|---|---|
| Auth | POST | /api/auth/register | 用户注册 |
| Auth | POST | /api/auth/login | 用户登录（JWT 见 Set-Cookie） |
| Auth | POST | /api/auth/logout | 登出（清除 Cookie） |
| Auth | GET | /api/auth/me | 获取当前登录用户 |
| Task | GET | /api/tasks | 获取任务列表 |
| Task | GET | /api/tasks/{id} | 获取任务详情 |
| Task | POST | /api/tasks | 创建任务 |
| Task | PUT | /api/tasks/{id} | 更新任务 |
| Task | DELETE | /api/tasks/{id} | 删除任务 |
| Team | GET | /api/teams | 团队列表（当前 `TeamController` 占位，见 §6.5.1） |
| Team | POST | /api/teams | 创建团队（占位，见 §6.5.1） |
| Team | GET | /api/teams/{teamId} | 团队详情（占位，见 §6.5.1） |
| Team | GET | /api/teams/{teamId}/members | 成员列表（占位，见 §6.5.1） |
| Team | POST | /api/teams/{teamId}/members | 添加成员（占位，见 §6.5.1） |
| Team | PUT | /api/teams/{teamId}/members/{userId}/role | 修改成员角色（占位，见 §6.5.1） |
| MyTask | GET | /api/my-tasks | 跨团队「我的任务」（assignee 为当前用户） |
| TeamTask | GET | /api/teams/{teamId}/tasks | 团队任务列表 |
| TeamTask | GET | /api/teams/{teamId}/tasks/{taskId} | 团队任务详情 |
| TeamTask | POST | /api/teams/{teamId}/tasks | 创建团队任务（Admin/Owner） |
| TeamTask | PUT | /api/teams/{teamId}/tasks/{taskId} | 完整更新团队任务（Admin/Owner） |
| TeamTask | PATCH | /api/teams/{teamId}/tasks/{taskId}/status | 仅更新状态（任务负责人 Member） |
| TeamTask | DELETE | /api/teams/{teamId}/tasks/{taskId} | 删除团队任务（Admin/Owner） |
| Lab3-Dep | GET | /api/tasks/{taskId}/dependencies | 个人任务前置依赖列表（任务所有者） |
| Lab3-Dep | POST | /api/tasks/{taskId}/dependencies | 添加个人任务依赖（任务所有者） |
| Lab3-Dep | DELETE | /api/tasks/{taskId}/dependencies/{dependsOnTaskId} | 删除个人任务依赖（任务所有者） |
| Lab3-Dep | GET | /api/teams/{teamId}/tasks/{taskId}/dependencies | 团队任务前置依赖列表（成员） |
| Lab3-Dep | POST | /api/teams/{teamId}/tasks/{taskId}/dependencies | 添加团队任务依赖（Admin/Owner） |
| Lab3-Dep | DELETE | /api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId} | 删除团队任务依赖（Admin/Owner） |
| Lab3-Lifecycle | POST | /api/teams/{teamId}/leave | 主动离开团队（Member/Admin） |
| Lab3-Lifecycle | POST | /api/teams/{teamId}/transfer-owner | 转让所有权（Owner） |
| Lab3-Lifecycle | DELETE | /api/teams/{teamId} | 解散团队（Owner） |
| Lab3-Activity | GET | /api/teams/{teamId}/activities | 团队活动日志（成员，分页） |
| Lab4-TaskLog | GET | /api/tasks/{taskId}/logs | 个人任务操作日志（任务 owner，limit 可选） |
| Lab4-TaskLog | GET | /api/teams/{teamId}/tasks/{taskId}/logs | 团队任务操作日志（成员，limit 可选） |

---

## Lab3 接口增量

> 设计依据：`docs/lab3_dev_plan.md` §3 / §5。

### Lab3 错误码（追加）

| 业务码 | HTTP | 名称 | 触发条件 |
|---|---|---|---|
| 60305 | 409 | `BLOCKED_BY_DEPENDENCY` | 试图把任务设为 DONE，但仍有未完成的前置任务 |
| 60306 | 400 | `DEPENDENCY_CYCLE` | 添加依赖将导致环 |
| 60307 | 400 | `DEPENDENCY_NOT_SAME_SCOPE` | 个人/团队跨类型依赖、团队任务跨团队依赖 |
| 60308 | 403 | `OWNER_CANNOT_LEAVE` | Owner 直接调用 leave 接口 |
| 60309 | 400 | `TRANSFER_TARGET_NOT_ADMIN` | 转让 Owner 时目标不是该团队 Admin |
| 60404 | 404 | `DEPENDENCY_NOT_FOUND` | 删除不存在的依赖关系 |

### 任务依赖

```
GET    /api/tasks/{taskId}/dependencies                     [Owner of personal task]
POST   /api/tasks/{taskId}/dependencies                     [Owner of personal task]    body: { dependsOnTaskId }
DELETE /api/tasks/{taskId}/dependencies/{dependsOnTaskId}   [Owner of personal task]

GET    /api/teams/{teamId}/tasks/{taskId}/dependencies                     [Member]
POST   /api/teams/{teamId}/tasks/{taskId}/dependencies                     [Admin/Owner]  body: { dependsOnTaskId }
DELETE /api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}   [Admin/Owner]
```

请求体（共用）：

```json
{ "dependsOnTaskId": 12 }
```

响应（添加成功）：

```json
{ "code": 0, "message": "依赖添加成功", "data": { "id": 33 } }
```

环检测、跨作用域校验在 Service 层完成，详见 `docs/lab3_dev_plan.md` §3.1。

### 团队生命周期

```
POST   /api/teams/{teamId}/leave                  [Member/Admin]
POST   /api/teams/{teamId}/transfer-owner         [Owner]   body: { newOwnerUserId }
DELETE /api/teams/{teamId}                        [Owner]
```

`leave` 副作用：该用户的未完成团队任务 `assignee_id` 置 NULL；已完成任务保留历史负责人，并在 `TeamTaskVO.assigneeLeftTeam = true`；
`transfer-owner` 副作用：原 Owner → ADMIN，目标 Admin → OWNER（同一事务内）；
`DELETE /api/teams/{teamId}` 副作用：物理删除，依赖外键 `ON DELETE CASCADE` 清理 members / tasks / dependencies / activities。

### 团队活动日志

```
GET /api/teams/{teamId}/activities  [Member]    query: limit (≤200, 默认 50), offset (默认 0)
```

返回数组按 `created_at DESC` 排序。

### 受影响的旧接口（行为变更，路径不变）

| 路径 | 变更内容 |
|---|---|
| `PATCH /api/teams/{teamId}/tasks/{taskId}/status` | 当目标 = DONE 时校验前置完成（60305） |
| `PUT   /api/teams/{teamId}/tasks/{taskId}` | 当目标 status = DONE 时同样校验 |
| `DELETE /api/teams/{teamId}/tasks/{taskId}` | 级联清理依赖 + 写活动日志 |
| `DELETE /api/teams/{teamId}/members/{userId}` | 未完成任务自动 unassign；已完成任务保留历史负责人；写活动日志并通知 Owner/Admin |
| `PUT    /api/tasks/{id}` | DONE 时校验前置（个人任务） |
| `DELETE /api/tasks/{id}` | 级联清理个人任务依赖 |

---

## Lab4 接口增量

> 设计依据：`docs/lab4_dev_plan.md` §6。  
> **团队任务操作日志**（`feature/backend-team-task-log`）**v1 + final 已全部实现**：创建 / 状态 / 基本信息 / 负责人 / 删除 / 依赖 / 离队 unassign 写日志，及成员可读查询接口。个人任务日志由 `feature/backend-personal-task-log` 负责。

### 任务操作日志 — 查询

```
GET /api/tasks/{taskId}/logs                           [Personal task owner]
GET /api/teams/{teamId}/tasks/{taskId}/logs           [Team member]
```

查询参数：

- `limit`：可选，默认 `20`；`limit <= 0` 时 Service 层按 `20` 处理；最大 `100`

返回字段（`TaskLogVO`）：

- `id`
- `taskId`
- `teamId`（个人任务为 `null`）
- `actorId`
- `actorName`
- `action`（见 `TaskLogAction` 枚举）
- `targetType`（团队任务为 `TEAM_TASK`）
- `summary`
- `detailJson`
- `taskTitleSnapshot`
- `createdAt`（格式 `yyyy-MM-dd HH:mm:ss`）

排序：按 `created_at DESC, id DESC` 倒序。

#### 团队任务日志查询 — 权限与错误

| 场景 | HTTP | `code` | `message`（示例） |
|---|---|---|---|
| 非团队成员 | 403 | `60301` (`NOT_TEAM_MEMBER`) | 您不是该团队成员 |
| 团队不存在（含已解散） | 404 | `60401` (`TEAM_NOT_FOUND`) | 团队不存在 |
| 任务不存在或不属于该 `teamId` | 404 | `60402` (`TEAM_TASK_NOT_FOUND`) | 团队任务不存在 |
| 路径参数非正整数 | 400 | `40000` (`PARAM_ERROR`) | 参数校验失败 |

无权限或资源不存在时，响应体 `data` 为 `null`，不得返回日志数组。

响应示例（成功）：

```json
{
  "code": 0,
  "message": "success",
  "data": [
    {
      "id": 2,
      "taskId": 15,
      "teamId": 3,
      "actorId": 7,
      "actorName": "team_member",
      "action": "TASK_STATUS_CHANGED",
      "targetType": "TEAM_TASK",
      "summary": "将任务状态从 TODO 改为 IN_PROGRESS",
      "detailJson": "{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}",
      "taskTitleSnapshot": "集成测试任务",
      "createdAt": "2026-06-08 14:30:00"
    },
    {
      "id": 1,
      "taskId": 15,
      "teamId": 3,
      "actorId": 5,
      "actorName": "team_admin",
      "action": "TASK_CREATED",
      "targetType": "TEAM_TASK",
      "summary": "创建了任务",
      "detailJson": null,
      "taskTitleSnapshot": "集成测试任务",
      "createdAt": "2026-06-08 14:00:00"
    }
  ]
}
```

权限说明：

- 个人任务日志仅任务 owner 可查看；
- 团队任务日志：调用方必须是该 `teamId` 的团队成员（`TeamPermissionService.requireMembership`）；查询前校验团队存在，再校验 `team_tasks` 中 `(taskId, teamId)` 匹配；
- 无权限访问不能只依赖前端隐藏按钮，后端必须返回合理错误。

### 团队任务操作日志 — 写入（final 已全部实现）

写入在 **`TeamTaskServiceImpl` / `TeamTaskDependencyServiceImpl` / `TeamLifecycleServiceImpl` 业务事务内**完成，调用 `TaskOperationLogService.recordTeamTaskAction`；`TeamTaskLogController` **仅负责查询**。操作人取自 `CurrentUserIdProvider.currentUserId()`，不信任前端传入的用户 ID。

| 业务操作 | HTTP 入口 | 写入时机 | `action` | `summary` | `detail_json` |
|---|---|---|---|---|---|
| 创建团队任务 | `POST /api/teams/{teamId}/tasks` | 任务落库成功后同事务写入 | `TASK_CREATED` | `创建了任务` | `null` |
| 负责人 PATCH 状态 | `PATCH /api/teams/{teamId}/tasks/{taskId}/status` | 状态实际变更后 | `TASK_STATUS_CHANGED` | `将任务状态从 {old} 改为 {new}` | `{"oldStatus":"...","newStatus":"..."}` |
| Admin PUT 完整更新 | `PUT /api/teams/{teamId}/tasks/{taskId}` | 状态实际变更后 | `TASK_STATUS_CHANGED` | 同上 | 同上 |
| Admin PUT 完整更新 | `PUT /api/teams/{teamId}/tasks/{taskId}` | 标题 / 描述 / 优先级 / 截止时间任一变化 | `TASK_UPDATED` | `更新了任务{字段}` | `{"changes":[{"field":"...","oldValue":"...","newValue":"..."}]}` |
| Admin PUT 完整更新 | `PUT /api/teams/{teamId}/tasks/{taskId}` | 负责人实际变更 | `TASK_ASSIGNEE_CHANGED` | `将任务负责人从 {oldName} 改为 {newName}` | `{"oldAssigneeId":...,"newAssigneeId":...,"oldAssigneeName":"...","newAssigneeName":"..."}` |
| 删除团队任务 | `DELETE /api/teams/{teamId}/tasks/{taskId}` | 任务删除前同事务写入 | `TASK_DELETED` | `删除了任务` | `null` |
| 添加团队任务依赖 | `POST /api/teams/{teamId}/tasks/{taskId}/dependencies` | 依赖落库成功后 | `TASK_DEPENDENCY_ADDED` | `添加了前置任务依赖` | `{"dependsOnTaskId":...,"dependsOnTitle":"..."}` |
| 删除团队任务依赖 | `DELETE /api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}` | 依赖删除前 | `TASK_DEPENDENCY_REMOVED` | `移除了前置任务依赖` | 同上 |
| 成员离开 / 被移除 | `POST .../leave` / `DELETE .../members/{userId}` | 任务 unassign 时（每个受影响任务一条） | `TASK_UNASSIGNED_BY_MEMBER_LEAVE` | `因成员离开取消任务指派` / `因成员被移除取消任务指派` | `{"formerAssigneeId":...,"formerAssigneeName":"...","trigger":"MEMBER_LEFT"|"MEMBER_REMOVED"}` |

**final 增量（基本信息）**：仅当 `title`、`description`、`priority`、`dueAt` 发生变化时写入 `TASK_UPDATED`；**不含** `status`、`assigneeId` 变更。

**final 增量（负责人）**：仅当 `assigneeId` 实际变化时写入 `TASK_ASSIGNEE_CHANGED`；`null` 显示为「未指派」。

**final 增量（删除）**：Admin/Owner `DELETE` 成功时写入 `TASK_DELETED`；日志在 `team_task_logs` 保留（无任务级联删除）。Lab3 依赖清理摘要仍写入 `team_activities`（仅 `totalRemoved > 0` 时）。

**团队任务写日志 action 一览**（均已实现）：

| `action` | 写入入口 |
|---|---|
| `TASK_CREATED` / `TASK_STATUS_CHANGED` / `TASK_UPDATED` / `TASK_ASSIGNEE_CHANGED` / `TASK_DELETED` | `TeamTaskServiceImpl` |
| `TASK_DEPENDENCY_ADDED` / `TASK_DEPENDENCY_REMOVED` | `TeamTaskDependencyServiceImpl` |
| `TASK_UNASSIGNED_BY_MEMBER_LEAVE` | `TeamLifecycleServiceImpl`（成员离开 / Owner 移除成员时 unassign） |

边界约定（当前行为）：

- 新旧状态相同：不追加 `TASK_STATUS_CHANGED` 日志；
- 基本信息字段均未变化：不追加 `TASK_UPDATED` 日志；
- 负责人未变化：不追加 `TASK_ASSIGNEE_CHANGED` 日志；
- 仅修改负责人：不写 `TASK_UPDATED`，写入 `TASK_ASSIGNEE_CHANGED`；
- 同一 PUT 同时改基本信息与状态：分别写入 `TASK_UPDATED` 与 `TASK_STATUS_CHANGED`（两条日志）；
- 同一 PUT 同时改负责人与基本信息：分别写入 `TASK_ASSIGNEE_CHANGED` 与 `TASK_UPDATED`（两条日志）；
- 因前置依赖未完成导致 PATCH/PUT 改 DONE 失败：不写状态变更日志；
- 删除成功后：任务行从 `team_tasks` 移除，但 `team_task_logs` 中历史记录保留；`GET .../logs` 因任务不存在返回 `60402`；
- 任务已存在但尚无日志记录（历史数据）：查询返回空数组 `[]`，HTTP 200。

#### 受团队任务写日志影响的旧接口（行为增量，路径不变）

| 路径 | Lab4 行为增量 |
|---|---|
| `POST /api/teams/{teamId}/tasks` | 成功后追加 1 条 `TASK_CREATED` 到 `team_task_logs` |
| `PATCH /api/teams/{teamId}/tasks/{taskId}/status` | 状态变更时追加 `TASK_STATUS_CHANGED` |
| `PUT /api/teams/{teamId}/tasks/{taskId}` | 状态变更时追加 `TASK_STATUS_CHANGED`；标题 / 描述 / 优先级 / 截止时间变更时追加 `TASK_UPDATED`；负责人变更时追加 `TASK_ASSIGNEE_CHANGED` |
| `DELETE /api/teams/{teamId}/tasks/{taskId}` | 删除前追加 1 条 `TASK_DELETED` 到 `team_task_logs`（Lab3 依赖清理活动仍写 `team_activities`） |
| `POST/DELETE .../tasks/{taskId}/dependencies` | 追加 `TASK_DEPENDENCY_ADDED` / `TASK_DEPENDENCY_REMOVED` |
| `POST .../leave`、`DELETE .../members/{userId}` | 每个被 unassign 的未完成任务追加 `TASK_UNASSIGNED_BY_MEMBER_LEAVE`；已完成任务保留原负责人并在列表/详情标记 `assigneeLeftTeam=true`；同时给 Owner/Admin 写站内通知 |

### 站内通知 — 成员离队提醒（Lab4-final）

成员主动离开或被 Owner 移出团队时，后端会给该团队 **Owner + Admin**（排除离队者本人）写入 `notifications`，提示重新分配被释放的未完成任务；已完成任务保留历史负责人。

```
GET  /api/notifications?unreadOnly=false&limit=20  [Current user]
GET  /api/notifications/unread-count              [Current user]
POST /api/notifications/{id}/read                  [Recipient only]
POST /api/notifications/read-all                   [Current user]
```

返回字段（`NotificationVO`）：

| 字段 | 类型 | 说明 |
|---|---|---|
| id | number | 通知 ID |
| recipientUserId | number | 收件人用户 ID |
| teamId | number \| null | 关联团队 |
| type | string | 语义 key，当前为 `MEMBER_LEFT_REASSIGN` |
| message | string | 前端可直接展示的通知文案 |
| payloadJson | string \| null | 结构化负载，含 `leftUserId`、`removedByOwner`、`unassignedCount`、`retainedDoneCount` |
| read | boolean | 是否已读 |
| createdAt | string | `yyyy-MM-dd HH:mm:ss` |

权限与边界：

- 通知收件人以后端登录态为准，不接受前端传入 userId；
- 单条标记已读时，若通知不属于当前用户，统一按「通知不存在」处理，避免越权探测；
- `limit` 最小按 1、最大按 100 处理。
