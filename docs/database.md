# 数据库设计文档

## 1. 设计目标
Lab1 阶段数据库设计目标如下：

- 支持用户注册与登录
- 支持个人任务的基础管理
- 保证不同用户之间任务隔离
- 保持结构清晰，便于后续扩展团队协作与权限系统

当前阶段采用两张核心表：
- `users`
- `tasks`

---

## 2. users 表

### 表用途
存储系统用户的基本账号信息。

### 字段设计

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 用户唯一标识 |
| username | VARCHAR(20) | 非空，唯一 | 用户名 |
| password_hash | VARCHAR(100) | 非空 | 加密后的密码 |
| created_at | DATETIME | 非空 | 创建时间 |
| updated_at | DATETIME | 非空 | 更新时间 |

### 字段约束说明
- 用户名只允许字母、数字、下划线
- 用户名长度为 4～20
- 用户名必须唯一
- 密码不得明文存储，必须采用加密哈希保存

---

## 3. tasks 表

### 表用途
存储用户创建的个人任务信息。

### 字段设计

| 字段名 | 类型 | 约束 | 说明 |
|---|---|---|---|
| id | BIGINT | 主键，自增 | 任务唯一标识 |
| user_id | BIGINT | 非空，外键 | 所属用户 |
| title | VARCHAR(100) | 非空 | 任务标题 |
| description | TEXT | 可空 | 任务描述 |
| status | ENUM | 非空 | 任务状态 |
| priority | ENUM | 非空 | 任务优先级 |
| due_at | DATETIME | 非空 | 截止时间 |
| created_at | DATETIME | 非空 | 创建时间 |
| updated_at | DATETIME | 非空 | 更新时间 |

### 枚举值约定
#### status
- `TODO`
- `IN_PROGRESS`
- `DONE`

#### priority
- `LOW`
- `MEDIUM`
- `HIGH`

---

## 4. 表关系设计
`tasks.user_id` 外键关联 `users.id`。

关系说明：
- 一个用户可以拥有多个任务
- 一个任务只属于一个用户

---

## 5. 设计理由
当前表设计满足 Lab1 的最小需求，并具有以下优点：

- 字段语义清晰，便于实现基础功能
- 用户与任务关系简单明确
- 方便后续扩展：
  - 可以增加任务指派人
  - 可以增加任务依赖关系
  - 可以增加团队或项目维度
  - 可以增加权限控制与审计日志

---

## 6. 初版 SQL 草案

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
    CONSTRAINT fk_tasks_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE
);