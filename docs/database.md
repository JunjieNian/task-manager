# 数据库设计文档

## 1. 文档说明

### 1.1 设计目标
Lab1 阶段数据库设计目标如下：

- 支持用户注册与登录
- 支持个人任务的基础管理
- 保证不同用户之间的任务隔离
- 保持结构清晰，便于后续扩展团队协作与权限系统

**当前仓库**在 Lab1 基础上已增加 **Lab2** 表（见 `backend/src/main/resources/schema.sql`），至少包括：`teams`、`team_members`、`team_tasks`（`team_tasks` 字段级说明见本文 **§13**）。下文 §2 表清单在 Lab1 核心表之外**并列列出** Lab2 表，避免与「仅两张表」的旧表述冲突。

### 1.2 设计原则
本项目数据库设计遵循以下原则：

1. 满足当前需求  
   Lab1 核心为 `users` 与 `tasks`；Lab2 增量表随协作功能引入，与 Lab1 表并存。

2. 结构简单清晰  
   表数量少，关系明确，便于开发和调试。

3. 便于后续扩展  
   为后续 Lab 的团队协作、任务指派、权限控制等功能预留扩展空间。

4. 保证数据一致性  
   通过主键、唯一约束、外键、枚举和索引等方式约束数据。

---

## 2. 数据库总体结构

### 2.1 表清单

| 表名 | 说明 |
|---|---|
| users | 存储用户账号信息 |
| tasks | 存储用户创建的个人任务信息（Lab1） |
| teams | Lab2：团队基本信息 |
| team_members | Lab2：团队成员与角色（`UNIQUE(team_id, user_id)`） |
| team_tasks | Lab2：团队任务（与个人任务表 `tasks` 隔离，见 §13） |
| notifications | Lab4-final：站内通知，当前用于成员离队后提醒 Owner/Admin |

### 2.2 实体关系概述（Lab1 核心）

- 一个用户可以拥有多个**个人任务**
- 一条个人任务只属于一个用户

**users 1 : N tasks**（个人任务）

### 2.3 Lab2 补充关系（简述）

- **teams 1 : N team_members**：一个团队多名成员；**users 1 : N team_members**。
- **teams 1 : N team_tasks**：团队任务归属团队；创建人、负责人引用 `users`。
- 详细外键与索引以 `schema.sql` 为准。

---

## 3. users 表设计

## 3.1 表用途
`users` 表用于存储系统用户的账号信息。

该表只存储当前阶段必要的认证相关字段，不存储与 Lab1 无关的扩展信息。

## 3.2 字段设计

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 用户唯一标识 |
| username | VARCHAR(20) | 非空，唯一 | 用户名 |
| password_hash | VARCHAR(100) | 非空 | 加密后的密码 |
| created_at | DATETIME | 非空 | 创建时间 |
| updated_at | DATETIME | 非空 | 更新时间 |

## 3.3 字段说明

### id
- 用途：作为用户主键
- 类型：`BIGINT`
- 原因：便于后续扩展与关联其他业务表

### username
- 用途：用户登录名
- 类型：`VARCHAR(20)`
- 约束：
  - 非空
  - 唯一
- 业务规则：
  - 只允许字母、数字、下划线
  - 长度 4 到 20

### password_hash
- 用途：存储加密后的密码
- 类型：`VARCHAR(100)`
- 约束：非空
- 说明：
  - 密码不得明文存储
  - 推荐使用 BCrypt 生成密码哈希

### created_at
- 用途：记录用户创建时间
- 类型：`DATETIME`
- 约束：非空

### updated_at
- 用途：记录用户最后更新时间
- 类型：`DATETIME`
- 约束：非空

## 3.4 设计说明
`users` 表当前只保存账号最小信息，原因如下：

- Lab1 不涉及头像、昵称、邮箱验证、角色体系等复杂功能
- 保持结构简单，更适合课程实验第一阶段
- 后续如需扩展，可以继续增加：
  - email
  - nickname
  - avatar_url
  - role
  - status

---

## 4. tasks 表设计

## 4.1 表用途
`tasks` 表用于存储用户自己的任务数据。

每条任务只属于一个用户，Lab1 阶段不涉及团队共享任务、任务指派和任务依赖。

## 4.2 字段设计

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 任务唯一标识 |
| user_id | BIGINT | 非空，外键 | 所属用户 ID |
| title | VARCHAR(100) | 非空 | 任务标题 |
| description | TEXT | 可空 | 任务描述 |
| status | ENUM | 非空 | 任务状态 |
| priority | ENUM | 非空 | 任务优先级 |
| due_at | DATETIME | 非空 | 截止时间 |
| created_at | DATETIME | 非空 | 创建时间 |
| updated_at | DATETIME | 非空 | 更新时间 |

## 4.3 字段说明

### id
- 用途：任务主键
- 类型：`BIGINT`
- 说明：唯一标识一条任务

### user_id
- 用途：标识任务所属用户
- 类型：`BIGINT`
- 约束：
  - 非空
  - 外键关联 `users.id`
- 说明：
  - 所有任务都必须属于某个用户
  - 用于实现用户间任务隔离

### title
- 用途：任务标题
- 类型：`VARCHAR(100)`
- 约束：非空
- 业务规则：
  - 长度建议 1 到 100
  - 创建和修改时必须校验

### description
- 用途：任务详细描述
- 类型：`TEXT`
- 约束：可空
- 业务规则：
  - 最长可在业务层限制为 2000 字符

### status
- 用途：任务状态
- 类型：`ENUM`
- 约束：非空
- 枚举值：
  - `TODO`
  - `IN_PROGRESS`
  - `DONE`

### priority
- 用途：任务优先级
- 类型：`ENUM`
- 约束：非空
- 枚举值：
  - `LOW`
  - `MEDIUM`
  - `HIGH`

### due_at
- 用途：任务截止时间
- 类型：`DATETIME`
- 约束：非空
- 说明：
  - 当前阶段允许设置过去时间
  - 原因是任务可能已经逾期

### created_at
- 用途：记录任务创建时间
- 类型：`DATETIME`
- 约束：非空

### updated_at
- 用途：记录任务更新时间
- 类型：`DATETIME`
- 约束：非空

---

## 5. 枚举设计说明

## 5.1 任务状态 status

| 值 | 含义 |
|---|---|
| TODO | 待处理 |
| IN_PROGRESS | 进行中 |
| DONE | 已完成 |

### 设计理由
当前状态设计足够覆盖 Lab1 的个人任务管理场景：

- `TODO` 表示尚未开始
- `IN_PROGRESS` 表示正在处理
- `DONE` 表示已完成

当前阶段不引入复杂状态流转限制，例如：
- 不强制要求必须从 `TODO` 才能进入 `IN_PROGRESS`
- 不限制是否允许从 `DONE` 改回其他状态

因为实验文档没有对复杂状态机提出要求，保持最小可运行实现更合理。

## 5.2 任务优先级 priority

| 值 | 含义 |
|---|---|
| LOW | 低 |
| MEDIUM | 中 |
| HIGH | 高 |

### 设计理由
优先级设计用于支持任务排序与展示，当前三档已经足够：

- 低优先级
- 中优先级
- 高优先级

后续如需更细粒度控制，可增加更多等级或数值映射。

---

## 6. 表关系设计

## 6.1 users 与 tasks 的关系
`tasks.user_id` 外键关联 `users.id`。

关系说明：
- 一个用户可以拥有多个任务
- 一个任务只属于一个用户

### 关系图（文字表示）
```text
users (1) ------ (N) tasks
```

## 6.2 外键约束意义
通过外键约束，可以保证：

- 任务必须关联一个真实存在的用户
- 删除用户时，可根据策略级联删除其任务

当前建议使用：

- `ON DELETE CASCADE`

这样当用户被删除时，其所有任务会自动删除，避免产生孤立数据。

---

## 7. 索引设计

## 7.1 users 表索引
### 唯一索引：username
用途：
- 保证用户名不重复
- 加快登录和注册时按用户名查询的速度

## 7.2 tasks 表索引
### 普通索引：user_id
用途：
- 加快按用户查询任务列表的速度
- 因为任务列表接口最常见的查询条件就是当前用户 ID

### 组合索引：user_id, status, priority
用途：
- 支持按用户、状态、优先级组合筛选任务
- 有利于后续任务列表功能扩展

---

## 8. 业务约束说明

## 8.1 用户相关约束
- 用户名不能为空
- 用户名必须唯一
- 用户名只允许字母、数字、下划线
- 用户名长度为 4 到 20
- 密码不得少于6位
- 密码不得明文存储

## 8.2 任务相关约束
- 任务标题不能为空
- 任务必须属于某个用户
- 任务状态必须是合法枚举值
- 任务优先级必须是合法枚举值
- 截止时间不能为空
- 用户只能查看和操作自己的任务

## 8.3 权限相关说明
数据库层面通过 `user_id` 建立任务归属关系；  
业务层面必须结合当前登录用户做校验：

- 查询任务详情时，必须校验该任务是否属于当前用户
- 更新任务时，必须校验该任务是否属于当前用户
- 删除任务时，必须校验该任务是否属于当前用户

不能只依赖前端控制，也不能信任前端传入的 `userId`。

---

## 9. SQL 建表草案

```sql
CREATE TABLE users (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    username VARCHAR(20) NOT NULL UNIQUE,
    password_hash VARCHAR(100) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);

CREATE TABLE tasks (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    title VARCHAR(100) NOT NULL,
    description TEXT,
    status ENUM('TODO', 'IN_PROGRESS', 'DONE') NOT NULL DEFAULT 'TODO',
    priority ENUM('LOW', 'MEDIUM', 'HIGH') NOT NULL DEFAULT 'MEDIUM',
    due_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_tasks_user
        FOREIGN KEY (user_id) REFERENCES users(id)
        ON DELETE CASCADE
);

CREATE INDEX idx_tasks_user_id ON tasks(user_id);
CREATE INDEX idx_tasks_user_status_priority ON tasks(user_id, status, priority);
```

---

## 10. 示例数据

## 10.1 users 表示例

| id | username | password_hash | created_at | updated_at |
|---|---|---|---|---|
| 1 | test_user | \$2a\$10\$example_hash | 2026-03-20 10:00:00 | 2026-03-20 10:00:00 |

## 10.2 tasks 表示例

| id | user_id | title | description | status | priority | due_at | created_at | updated_at |
|---|---|---|---|---|---|---|---|---|
| 1 | 1 | 完成接口设计 | 确定注册登录与任务接口 | TODO | HIGH | 2026-03-26 20:00:00 | 2026-03-20 10:00:00 | 2026-03-20 10:00:00 |
| 2 | 1 | 完成前端页面 | 实现登录页和任务列表页 | IN_PROGRESS | MEDIUM | 2026-03-28 18:00:00 | 2026-03-21 09:00:00 | 2026-03-21 14:20:00 |

---

## 11. 设计合理性说明

## 11.1 Lab1 为何以两张核心表为起点
Lab1 的目标是完成最小可运行版本，因此先只建模最核心的两个实体：**用户**与**个人任务**（`users`、`tasks`），避免过早引入复杂表结构。

Lab2 在此基础上增量增加 `teams`、`team_members`、`team_tasks` 等表（见 §2.1），与个人任务表并存、语义隔离。

## 11.2 为什么任务表不直接保存用户名
因为用户名属于用户信息，任务只需保存 `user_id` 即可。

这样做的优点是：
- 避免数据冗余
- 保证一致性
- 修改用户名时不需要同步修改任务表

## 11.3 为什么使用枚举
对于状态和优先级，当前取值范围固定且数量少，使用枚举可以：

- 限制非法值写入数据库
- 让语义更清晰
- 便于后续前后端统一处理

## 11.4 为什么保留 created_at 和 updated_at
这两个字段可以支持：

- 前端展示创建时间和更新时间
- 任务列表在状态、截止时间、优先级相同时，按 `updated_at` 降序排序（见 `docs/api.md` §6.1）
- 后续做操作审计、历史记录扩展

---

## 12. 后续扩展方向

在 Lab1 核心表与已引入的 Lab2 表（见 §2.1）基础上，仍可继续扩展：

### 用户维度扩展
- nickname
- email
- avatar_url
- role
- status

### 任务维度扩展
- assignee_id
- creator_id
- project_id
- parent_task_id
- is_deleted
- reminder_time

### 协作维度扩展
已在 Lab2 落地的协作相关表：`teams`、`team_members`、`team_tasks`（见 §2.1、§13 与 `schema.sql`）。仍可扩展例如：

- 项目维度（`project` 等）
- 任务依赖、评论、操作日志

---

## 13. Lab2：`team_tasks` 表（团队任务）

> 本节仅描述 **团队任务** 持久化，与 Lab1 的 `tasks`（个人任务）表隔离。建表脚本见 `backend/src/main/resources/schema.sql`。

### 13.1 表用途

存储团队空间下的任务，通过 `team_id` 归属团队；`creator_id` / `assignee_id` 引用 `users`。列表与「我的任务」聚合查询的排序约定见 `docs/api.md` §6.6。

### 13.2 字段设计

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 团队任务主键 |
| team_id | BIGINT | 非空，外键 → `teams.id` | 所属团队 |
| creator_id | BIGINT | 非空，外键 → `users.id` | 创建人（创建接口写入当前用户） |
| assignee_id | BIGINT | 可空，外键 → `users.id` | 负责人；可为 `NULL` 表示未指派 |
| title | VARCHAR(100) | 非空 | 标题 |
| description | TEXT | 可空 | 描述 |
| status | VARCHAR(20) | 非空 | `TODO` / `IN_PROGRESS` / `DONE` |
| priority | VARCHAR(20) | 非空 | `LOW` / `MEDIUM` / `HIGH` |
| due_at | DATETIME | 非空 | 截止时间 |
| created_at | DATETIME | 非空 | 创建时间 |
| updated_at | DATETIME | 非空 | 更新时间 |

### 13.3 索引与外键（与 `schema.sql` 一致）

- `INDEX idx_team_tasks_team_id (team_id)`：按团队列任务列表。
- `INDEX idx_team_tasks_assignee_id (assignee_id)`：按负责人聚合（如「我的任务」查询）。
- 外键：`team_id` 随团队删除级联；`creator_id` 受限删除；`assignee_id` 删除用户时置空（`ON DELETE SET NULL`）。

---

## 14. Lab3 增量表

> 设计依据：`docs/lab3_dev_plan.md` §3 / §4.1。

### 14.1 `personal_task_dependencies`

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 依赖边主键 |
| task_id | BIGINT | 非空，外键 → `tasks.id` `ON DELETE CASCADE` | 后继任务（依赖方） |
| depends_on_task_id | BIGINT | 非空，外键 → `tasks.id` `ON DELETE CASCADE` | 前置任务（被依赖方） |
| created_at | DATETIME | 非空 | 创建时间 |

约束 / 索引：
- `UNIQUE (task_id, depends_on_task_id)`：同一对依赖只允许存在一条；
- `CHECK (task_id <> depends_on_task_id)`：禁止自依赖；
- `INDEX idx_ptd_task` / `idx_ptd_depends`：双向遍历前置 / 后继。

### 14.2 `team_task_dependencies`

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 依赖边主键 |
| team_id | BIGINT | 非空，外键 → `teams.id` `ON DELETE CASCADE` | 所属团队 |
| task_id | BIGINT | 非空，外键 → `team_tasks.id` `ON DELETE CASCADE` | 后继任务 |
| depends_on_task_id | BIGINT | 非空，外键 → `team_tasks.id` `ON DELETE CASCADE` | 前置任务 |
| created_at | DATETIME | 非空 | 创建时间 |

约束 / 索引：
- `UNIQUE (team_id, task_id, depends_on_task_id)`；
- `CHECK (task_id <> depends_on_task_id)`；
- `INDEX idx_ttd_team_task (team_id, task_id)`：按团队列依赖；
- 跨团队依赖在 Service 层用 `team_id` 校验拒绝（错误码 `DEPENDENCY_NOT_SAME_SCOPE`）。

### 14.3 `team_activities`

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 日志主键 |
| team_id | BIGINT | 非空，外键 → `teams.id` `ON DELETE CASCADE` | 所属团队 |
| actor_id | BIGINT | 非空 | 操作发起人 user_id |
| action | VARCHAR(64) | 非空 | 动作语义 key（`TASK_CREATED` / `OWNER_TRANSFERRED` 等） |
| target_type | VARCHAR(32) | 非空 | 目标对象类型（`TEAM_TASK` / `TEAM_MEMBER` / ...） |
| target_id | BIGINT | 可空 | 目标 ID（如解散团队等无单一目标场景为 NULL） |
| payload_json | TEXT | 可空 | 附加结构化负载，JSON 字符串 |
| created_at | DATETIME | 非空 | 创建时间 |

索引：`idx_ta_team_created (team_id, created_at)`，按团队拉取活动按时间倒序。

### 14.4 删除任务时的依赖清理

DB 层：所有依赖外键均 `ON DELETE CASCADE`，足以兜底。
Service 层（防御性双保险）：删除任务前显式调用
`*TaskDependencyService.removeAllRelations(...)`，目的是：
1. 写活动日志（"任务 X 被删除，已解除 N 条依赖"）；
2. 给前端返回 `DependencyImpactVO` 受影响计数。

---

## 15. Lab4：任务操作日志表

> 设计依据：`docs/lab4_dev_plan.md` §5 / §6。  
> 表结构在 `feature/lab4-init` 锁定；**团队任务写日志**已在 `feature/backend-team-task-log` **v1 + final 全部接入**（2026-06-14 收口）。

### 15.1 `personal_task_logs`

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 日志主键 |
| task_id | BIGINT | 非空 | 个人任务 ID |
| owner_user_id | BIGINT | 非空 | 任务 owner，用于权限过滤 |
| actor_id | BIGINT | 非空 | 实际操作人 |
| actor_name_snapshot | VARCHAR(100) | 非空 | 操作人用户名快照 |
| action | VARCHAR(64) | 非空 | 动作语义 key，如 `TASK_CREATED` |
| target_type | VARCHAR(32) | 非空 | 目标对象类型，如 `PERSONAL_TASK` |
| summary | VARCHAR(255) | 非空 | 前端可直接展示的简要摘要 |
| detail_json | TEXT | 可空 | 结构化 before / after 细节 |
| task_title_snapshot | VARCHAR(100) | 可空 | 任务标题快照 |
| created_at | DATETIME | 非空 | 创建时间 |

索引：
- `idx_ptl_task_created (task_id, created_at)`
- `idx_ptl_owner_created (owner_user_id, created_at)`

说明：
- 为保留删除任务后的历史记录，本表不对 `tasks.id` 建级联删除外键。

### 15.2 `team_task_logs`

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 日志主键 |
| team_id | BIGINT | 非空 | 所属团队 |
| task_id | BIGINT | 非空 | 团队任务 ID |
| actor_id | BIGINT | 非空 | 实际操作人 |
| actor_name_snapshot | VARCHAR(100) | 非空 | 操作人用户名快照 |
| action | VARCHAR(64) | 非空 | 动作语义 key，如 `TASK_STATUS_CHANGED` |
| target_type | VARCHAR(32) | 非空 | 目标对象类型，如 `TEAM_TASK` |
| summary | VARCHAR(255) | 非空 | 前端可直接展示的简要摘要 |
| detail_json | TEXT | 可空 | 结构化 before / after 细节 |
| task_title_snapshot | VARCHAR(100) | 可空 | 任务标题快照 |
| created_at | DATETIME | 非空 | 创建时间 |

索引：
- `idx_ttl_team_task_created (team_id, task_id, created_at)`
- `idx_ttl_team_created (team_id, created_at)`

说明：
- 查询维度按 `team_id + task_id` 组合过滤；
- 为保留删除后的历史记录，本表不对 `team_tasks.id` 建级联删除外键。

**写入规则**（`TeamTaskServiceImpl` / `TeamTaskDependencyServiceImpl` / `TeamLifecycleServiceImpl` → `TaskOperationLogServiceImpl.recordTeamTaskAction`）：

| `action` | 触发条件 | 主要字段 |
|---|---|---|
| `TASK_CREATED` | `POST` 创建团队任务成功 | `summary = "创建了任务"`，`task_title_snapshot = 任务标题`，`detail_json = null` |
| `TASK_STATUS_CHANGED` | `PATCH .../status` 或 `PUT .../tasks/{id}` 且状态实际变化 | `summary` 含前后状态文本；`detail_json` 为 `{"oldStatus":"...","newStatus":"..."}` |
| `TASK_UPDATED` | `PUT .../tasks/{id}` 且标题 / 描述 / 优先级 / 截止时间任一变化 | `summary` 如「更新了任务标题」；`detail_json` 为 `{"changes":[...]}` |
| `TASK_ASSIGNEE_CHANGED` | `PUT .../tasks/{id}` 且负责人实际变化 | `summary` 如「将任务负责人从 A 改为 B」；`detail_json` 含 `oldAssigneeId` / `newAssigneeId` 及名称快照 |
| `TASK_DELETED` | `DELETE .../tasks/{id}` 成功 | `summary = "删除了任务"`；`task_title_snapshot = 删除前标题`；`detail_json = null` |
| `TASK_DEPENDENCY_ADDED` | `POST .../dependencies` 成功 | `summary = "添加了前置任务依赖"`；`target_type = TASK_DEPENDENCY` |
| `TASK_DEPENDENCY_REMOVED` | `DELETE .../dependencies/{dependsOnTaskId}` 成功 | `summary = "移除了前置任务依赖"` |
| `TASK_UNASSIGNED_BY_MEMBER_LEAVE` | 成员离开 / 被 Owner 移除时 unassign | `summary` 含离开或被移除；`detail_json` 含 `trigger` |

- **final（已完成）**：团队任务 final 版写入规则已全部接入上述 `action`。

---

## 16. Lab4-final：站内通知表

`notifications` 用于面向单个收件人发送提醒。当前触发点为成员主动离开团队或被 Owner 移出团队后，提醒 Owner/Admin 重新分配被释放的未完成任务；已完成任务保留历史负责人。

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 通知主键 |
| recipient_user_id | BIGINT | 非空 | 收件人 user_id |
| team_id | BIGINT | 可空 | 关联团队 |
| type | VARCHAR(64) | 非空 | 通知类型，如 `MEMBER_LEFT_REASSIGN` |
| message | VARCHAR(500) | 非空 | 前端可直接展示的通知文案 |
| payload_json | TEXT | 可空 | 结构化负载，含离队成员、任务计数等 |
| is_read | BOOLEAN | 非空，默认 false | 是否已读 |
| created_at | DATETIME | 非空，默认当前时间 | 创建时间 |

索引：
- `idx_notif_recipient_read_created (recipient_user_id, is_read, created_at)`：支持当前用户通知栏倒序分页与未读数查询。

设计说明：
- 不对团队或任务建级联外键：通知是用户维度的历史提醒，不应因团队/任务删除而自动消失。
- 标记已读时必须校验 `recipient_user_id` 为当前用户，避免越权读取或篡改他人通知。
