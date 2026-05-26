# Lab3 开发方案（第 4 组）

> 基础前提：在 Lab1（个人任务）+ Lab2（团队 / 角色 / 团队任务）已交付的代码库（项目目录沿用 `Lab1/`）上做**受控演化**。
> 包名约定：保留 `com.example.lab1`，不做大规模重命名。
> 主线目标：在不回退 Lab1/Lab2 既有功能前提下，落地"任务依赖、删除任务依赖处理、成员离开/移除、Owner 离开 / 团队解散、团队活动日志"五项复杂业务规则。

---

## 1. 评分结构与核心目标

Lab3 不只是堆功能，重点是 **复杂业务规则下的需求分析与系统演化**。具体目标：

1. 引入"任务依赖"图模型，要求在状态变更与删除时正确处理；
2. 设计成员离开 / 被移出后任务的归属变化；
3. 设计 Owner 离开 / 团队解散的安全路径；
4. 引入团队活动日志，让"角色与权限"行为可追溯；
5. 完整保留 Lab1/Lab2 既有路由、字段、错误码不回退。

| 类别 | 关键项 |
|---|---|
| 功能实现 | 任务依赖（个人 + 团队）/ 删除任务级联清理 / 成员离开自动 unassign / Owner 转让 / 团队解散 / 活动日志 |
| 技术与工程质量 | Git 协作（≥ 5 次/人）、代码整洁 + Javadoc、CodeArts 质量门禁、防御性编程、单元测试 |
| AI 协作与设计说明 | AI 使用记录 / 关键设计决策 / **需求确认与设计决策**（Lab3 重点章节） |

---

## 2. 用户已确认的关键决策

| # | 开放问题 | 决策 |
|---|---|---|
| 1 | 删除任务时依赖处理 | **清理依赖关系 + 保留后继任务** |
| 2 | 成员离开 / 被移出后任务处理 | **自动设为未分配（assignee_id = NULL）** |
| 3 | Owner 是否可主动离开 | **必须先转让所有权**（转让对象限定为当前团队 Admin），转让后原 Owner 降为 Admin |
| 4 | 团队活动日志 | **引入简版日志**（新增 `team_activities` 表 + 关键操作记录） |

> 这四条决策会在 `Lab1/docs/lab3_decisions.md` 中以"问题—候选方案—权衡—决策—影响"五段格式留档，作为报告"需求确认与设计决策"章节原料。

---

## 3. 设计决策

### 3.1 任务依赖建模（双表隔离 + 策略模式）

- 沿袭 Lab2 "个人任务 / 团队任务双表隔离" 原则，新增**两张依赖表**：
  - `personal_task_dependencies(id, task_id, depends_on_task_id, created_at)`
    - 外键约束限定到 `tasks.id`
    - `UNIQUE(task_id, depends_on_task_id)`
    - `CHECK(task_id <> depends_on_task_id)`
  - `team_task_dependencies(id, team_id, task_id, depends_on_task_id, created_at)`
    - 外键约束限定到 `team_tasks.id`
    - `UNIQUE(team_id, task_id, depends_on_task_id)`
    - 同 team 内才能依赖（Service 层校验，DB 层用 `team_id` 索引保证查询效率）
- 二者在权限校验、归属判断、前端展示上不同，但 **核心算法（环检测、DONE 校验）一致** → 用**策略模式**：
  - 抽象接口 `TaskDependencyService<T>`
  - `PersonalTaskDependencyService` / `TeamTaskDependencyService` 两个实现
  - 公共算法（DAG 环检测）抽到工具类 `service/util/DependencyGraphChecker`
- DB 层都加 `ON DELETE CASCADE`；Service 层在删除任务前显式 `removeAllRelations(taskId)` 做防御性双保险，并据此返回受影响计数 / 写活动日志。

### 3.2 删除任务策略（清理 + 保留）

- 选 "清理依赖 + 保留后继"：删除任务前后端都不阻拦，但要清理 `*_task_dependencies` 中所有 `task_id = X OR depends_on_task_id = X` 的行；后继任务保留并自动解除依赖。
- DB 已在外键加 `ON DELETE CASCADE`；Service 层 `deleteTask` 在删除任务前显式调用 `dependencyService.removeAllRelations(taskId)` 以便：
  1. 写活动日志（"任务 X 被删除，已解除 N 条依赖"）
  2. 给前端返回受影响计数（`DependencyImpactVO`）

### 3.3 成员离开 / 被移出 + 任务处理

- 端点：
  - `POST /api/teams/{teamId}/leave`（Member / Admin 主动离开）
  - 已有 `DELETE /api/teams/{teamId}/members/{userId}`（Owner 移除）—— **强化**：原实现可能未处理任务，本次必须补全
- 两个端点都进入同一个 Service 方法 `leaveTeam(teamId, userId, byOwner)` 做：
  1. 校验：Owner 不能走此路径（要走 transferOwnership 或 dissolveTeam）
  2. 把该用户分配的所有 `team_tasks.assignee_id` 置 NULL
  3. 删除 `team_members` 记录
  4. 写活动日志
- 离开 / 移除后若调用方携带（仍有效的）JWT 访问该团队接口 → `requireMembership` 抛 `NOT_TEAM_MEMBER(60301)` → 403。

### 3.4 Owner 转让 + 团队解散

- 新增端点：
  - `POST /api/teams/{teamId}/transfer-owner` body `{newOwnerUserId}` —— 限制：目标必须是该团队 Admin；事务中：原 Owner → ADMIN，目标 ADMIN → OWNER
  - `DELETE /api/teams/{teamId}` —— Owner 专用，物理删除团队（依靠 `ON DELETE CASCADE` 清理 `team_members` / `team_tasks` / `team_task_dependencies` / `team_activities`）
- 解散后原成员访问 `/api/teams/{teamId}/**` → `TEAM_NOT_FOUND(60401)` → 404；前端清除该团队卡片 + 跳回 `/teams`。

### 3.5 团队活动日志（简版）

- 新表 `team_activities(id, team_id, actor_id, action, target_type, target_id, payload_json, created_at)`：
  - 索引：`team_id`、`created_at DESC`
  - `payload_json` 用 `TEXT/JSON` 列保存补充信息（如 "解除 N 条依赖"、"目标任务从 in_progress 改为 done"）
- 在 `lab3-init` 中提供 `ActivityLogService` 接口 + 单实现，由两条后端分支在写操作后调用。
- 新增 `GET /api/teams/{teamId}/activities`（成员可读，分页 limit=50）。
- 前端在团队空间增加"活动" Tab。

### 3.6 DONE 状态前置校验

- `patchStatus` / `updateTask` 中：当目标状态为 `DONE` 时，调依赖 Service 检查所有前置任务是否都已完成，否则抛 `BLOCKED_BY_DEPENDENCY(60305)` → 409 Conflict + 提示"还有 N 个前置任务未完成"。
- 个人任务的 `PUT /api/tasks/{id}` 同样校验。

---

## 4. 数据库与错误码增量

### 4.1 新增表（`schema.sql` 增量段，不修改 Lab1/Lab2 既有表）

```sql
-- 个人任务依赖
CREATE TABLE IF NOT EXISTS personal_task_dependencies (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  task_id         BIGINT NOT NULL,
  depends_on_task_id BIGINT NOT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_ptd_task         FOREIGN KEY (task_id)            REFERENCES tasks(id) ON DELETE CASCADE,
  CONSTRAINT fk_ptd_depends      FOREIGN KEY (depends_on_task_id) REFERENCES tasks(id) ON DELETE CASCADE,
  CONSTRAINT uq_ptd              UNIQUE (task_id, depends_on_task_id),
  CONSTRAINT ck_ptd_no_self      CHECK (task_id <> depends_on_task_id)
);
CREATE INDEX idx_ptd_task    ON personal_task_dependencies(task_id);
CREATE INDEX idx_ptd_depends ON personal_task_dependencies(depends_on_task_id);

-- 团队任务依赖
CREATE TABLE IF NOT EXISTS team_task_dependencies (
  id              BIGINT PRIMARY KEY AUTO_INCREMENT,
  team_id         BIGINT NOT NULL,
  task_id         BIGINT NOT NULL,
  depends_on_task_id BIGINT NOT NULL,
  created_at      DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_ttd_team         FOREIGN KEY (team_id)            REFERENCES teams(id)      ON DELETE CASCADE,
  CONSTRAINT fk_ttd_task         FOREIGN KEY (task_id)            REFERENCES team_tasks(id) ON DELETE CASCADE,
  CONSTRAINT fk_ttd_depends      FOREIGN KEY (depends_on_task_id) REFERENCES team_tasks(id) ON DELETE CASCADE,
  CONSTRAINT uq_ttd              UNIQUE (team_id, task_id, depends_on_task_id),
  CONSTRAINT ck_ttd_no_self      CHECK (task_id <> depends_on_task_id)
);
CREATE INDEX idx_ttd_team_task ON team_task_dependencies(team_id, task_id);

-- 团队活动日志
CREATE TABLE IF NOT EXISTS team_activities (
  id           BIGINT PRIMARY KEY AUTO_INCREMENT,
  team_id      BIGINT NOT NULL,
  actor_id     BIGINT NOT NULL,
  action       VARCHAR(64)  NOT NULL,
  target_type  VARCHAR(32)  NOT NULL,
  target_id    BIGINT       NULL,
  payload_json TEXT         NULL,
  created_at   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
  CONSTRAINT fk_ta_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE
);
CREATE INDEX idx_ta_team_created ON team_activities(team_id, created_at DESC);
```

### 4.2 新增 ErrorCode（追加到 `common/ErrorCode.java`，不动既有 60xxx 段）

| 代码 | 名称 | HTTP | 触发条件 |
|---|---|---|---|
| 60305 | `BLOCKED_BY_DEPENDENCY` | 409 | 试图把任务设为 DONE，但有未完成的前置 |
| 60306 | `DEPENDENCY_CYCLE` | 400 | 添加依赖将导致环 |
| 60307 | `DEPENDENCY_NOT_SAME_SCOPE` | 400 | 个人/团队任务跨类型依赖、团队任务跨团队依赖 |
| 60308 | `OWNER_CANNOT_LEAVE` | 403 | Owner 直接调 leave |
| 60309 | `TRANSFER_TARGET_NOT_ADMIN` | 400 | 转让目标不是该团队 Admin |
| 60404 | `DEPENDENCY_NOT_FOUND` | 404 | 删除不存在的依赖关系 |

> `BusinessExceptionHttpStatusMapper` 同步增加映射；`GlobalExceptionHandler` 兜底分支保留。

---

## 5. 新增 / 修改 API 契约

### 5.1 任务依赖

```
GET    /api/tasks/{taskId}/dependencies                    [Owner of personal task]
POST   /api/tasks/{taskId}/dependencies                    [Owner of personal task]    body: {dependsOnTaskId}
DELETE /api/tasks/{taskId}/dependencies/{dependsOnTaskId}  [Owner of personal task]

GET    /api/teams/{teamId}/tasks/{taskId}/dependencies                    [Member]
POST   /api/teams/{teamId}/tasks/{taskId}/dependencies                    [Admin/Owner] body: {dependsOnTaskId}
DELETE /api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}  [Admin/Owner]
```

### 5.2 团队生命周期

```
POST   /api/teams/{teamId}/leave                  [Member/Admin]
POST   /api/teams/{teamId}/transfer-owner         [Owner]      body: {newOwnerUserId}
DELETE /api/teams/{teamId}                        [Owner]
```

### 5.3 活动日志

```
GET    /api/teams/{teamId}/activities             [Member]    query: limit, offset
```

### 5.4 受影响的旧接口（行为变更，路径不变）

```
PATCH  /api/teams/{teamId}/tasks/{taskId}/status   现在校验前置任务完成
PUT    /api/teams/{teamId}/tasks/{taskId}          现在校验前置任务完成（若 status=DONE）
DELETE /api/teams/{teamId}/tasks/{taskId}          现在级联清理依赖 + 写活动日志
DELETE /api/teams/{teamId}/members/{userId}        现在自动 unassign 该用户的任务 + 写活动日志
PUT    /api/tasks/{id}                             同样校验前置任务（个人任务）
DELETE /api/tasks/{id}                             同样级联清理个人任务依赖
```

---

## 6. 增量影响分析（写进报告）

| Lab3 改动 | 影响的 Lab1/Lab2 旧逻辑 | 必须修改的原因 | 验证方式 |
|---|---|---|---|
| 任务依赖 | 任务状态变更 / 删除任务 | DONE 与 DELETE 受依赖约束 | 新增 Service / Controller 单测覆盖被前置阻塞、删除时清依赖 |
| 成员离开 | `TeamServiceImpl.removeMember` / 团队任务 assignee | 离队后任务归属和权限变化 | 测试离队后 patchStatus 返回 403、被 unassign 的任务回退到未分配状态 |
| Owner 转让 | `TeamServiceImpl` 角色切换 / 权限矩阵 | 一次事务内两人角色对调 | 测试转让后原 Owner 不能再调 Owner-only 接口、新 Owner 可以 |
| 团队解散 | 团队空间 / 跨团队聚合 my-tasks | 团队不存在后所有派生数据需失效 | 解散后 `GET /api/teams/{id}/**` 返回 404；my-tasks 不再返回相关任务 |
| 活动日志 | 写操作的执行路径 | 增加 audit 切面（轻侵入） | 调一次写操作后查 `GET /activities` 验证条目存在 |

---

## 7. 分支分工（不指定具体组员）

| 分支 | 责任范围 | 主要文件 |
|---|---|---|
| `feature/lab3-init`（**组长**） | DB schema 增量、所有 Lab3 新实体 / Repository / DTO / Service 接口骨架、ErrorCode 60305-309 / 60404 / 6xxxx 段、活动日志骨架、前端 API/Store/路由占位、文档（本 plan + 决策记录） | `schema.sql`、`entity/PersonalTaskDependency.java`、`entity/TeamTaskDependency.java`、`entity/TeamActivity.java`、`repository/*Repository.java`、`dto/Dependency*.java`、`dto/ActivityVO.java`、`service/(Personal|Team)TaskDependencyService.java`、`service/ActivityLogService.java`、`common/ErrorCode.java` |
| `feature/backend-task-dependency` | 个人 + 团队任务依赖 Service 实现（含**环检测**：DFS / 拓扑判断；**DONE 前置校验**）+ Controller 实现 + 删除任务时清依赖（修改 `TaskService` / `TeamTaskService`）+ 单测；策略模式落地 | `service/impl/PersonalTaskDependencyServiceImpl.java`、`service/impl/TeamTaskDependencyServiceImpl.java`、`service/util/DependencyGraphChecker.java`、`controller/PersonalTaskDependencyController.java`、`controller/TeamTaskDependencyController.java`、修改 `TaskServiceImpl.deleteTask` + `TeamTaskServiceImpl.deleteTask/patchStatus/updateTask` |
| `feature/backend-team-lifecycle` | `leaveTeam` / `transferOwner` / `dissolveTeam` Service+Controller；强化 `removeMember` 在事务里 unassign 任务；连入 `ActivityLogService`；单测覆盖正常 + 异常路径 | 修改 `TeamServiceImpl`，新增 `TeamLifecycleController`（或并入 `TeamController`），`controller/TeamActivityController.java`，`service/impl/ActivityLogServiceImpl.java` |
| `feature/frontend-task-dependency` | 任务详情页（个人 + 团队各一）展示前置 / 后继 + 添加 / 删除依赖弹窗 + DONE 受阻提示；任务列表受阻状态徽标；前端环检测前置（user-friendly 提示） | `views/TaskDetailView.vue` 增强、`views/TeamSpaceView.vue` 任务详情区增强、`components/TaskDependencyPanel.vue` 新建、`api/dependency.js`、`stores/dependency.js` |
| `feature/frontend-team-lifecycle` | 团队空间：离开团队按钮 / 解散团队按钮 / 转让所有权对话框 / "未分配" 任务徽标 / 活动日志 Tab；按权限隐显；错误提示与跳转 | `views/TeamSpaceView.vue` 增强、`components/TransferOwnerDialog.vue`、`components/TeamActivityList.vue`、`api/team.js` 扩展、`api/activity.js`、`stores/team.js` 增加 leave/transfer/dissolve actions |
| `feature/lab3-integration`（**组长**） | 4 个 feature 分支合并到 develop 后联调；CodeArts 质量门禁；补 README + 数据库迁移说明；报告材料采集（截图） | 所有联调修复 + README + `lab3_dev_plan.md` 收尾 |

> **集成顺序**：`lab3-init` → 4 个 feature 并行 → 后端 2 个先合 develop（B → C）→ 前端 2 个再合（D → E）→ `lab3-integration` 收口 → develop 合 main。tag 建议 `v3.0.0`。
>
> **Commit 要求**：每位成员不少于 5 次 commit；提交粒度参考 Lab2 拆分模板（实现核心 → 边界 → 测试 → 修 review）。

---

## 8. 组长初始化清单（在 `feature/lab3-init` 完成）

### 8.1 数据库（追加到 `backend/src/main/resources/schema.sql`）

- 三张新表 + 索引 + 外键 `ON DELETE CASCADE`（见 §4.1）

### 8.2 后端骨架

- 3 个 Entity：`PersonalTaskDependency` / `TeamTaskDependency` / `TeamActivity`（JPA 注解齐全，可直接建表）
- 3 个 Repository：基础方法包含 `findByTaskId` / `findByDependsOnTaskId` / `findByTeamIdOrderByCreatedAtDesc` / `deleteByTaskIdOrDependsOnTaskId` 等
- 6 个 DTO：
  - `PersonalDependencyVO` / `TeamDependencyVO`
  - `AddDependencyRequest`（含 `@NotNull @Positive` 的 `dependsOnTaskId`）
  - `TransferOwnerRequest`（含 `@NotNull @Positive` 的 `newOwnerUserId`）
  - `TeamActivityVO`
  - `DependencyImpactVO`（删除任务返回的"影响后继 N 条 / 解除依赖 N 条"）
- 3 个 Service 接口 + 全部 `throw UnsupportedOperationException("TODO: Lab3")` 的 Impl 骨架：
  - `PersonalTaskDependencyService` / `TeamTaskDependencyService`（共用接口或直接独立）
  - `ActivityLogService`
  - `TeamLifecycleService`（leave / transferOwner / dissolveTeam）
- 5 个 Controller 骨架（`@Valid` + 路由）：
  - `PersonalTaskDependencyController`
  - `TeamTaskDependencyController`
  - `TeamLifecycleController`（或并入 `TeamController`）
  - `TeamActivityController`
- ErrorCode 60305 / 60306 / 60307 / 60308 / 60309 / 60404 追加；`BusinessExceptionHttpStatusMapper` 同步加映射
- 单元测试空壳（5 个测试类）+ 用例提示注释：
  - `PersonalTaskDependencyServiceImplTest`（环检测、DONE 阻塞、删除清理）
  - `TeamTaskDependencyServiceImplTest`（同上 + 跨团队拒绝）
  - `TeamLifecycleServiceImplTest`（OwnerCannotLeave、transferTargetNotAdmin、解散级联）
  - `TeamTaskDependencyControllerWebTest`
  - `TeamLifecycleControllerWebTest`

### 8.3 前端骨架

- API：`src/api/dependency.js`（personal + team 共用文件，方法签名分开）、`src/api/activity.js`、`src/api/team.js` 增 `leave` / `transferOwner` / `dissolve`
- Store：`src/stores/dependency.js`、`src/stores/team.js` action 占位（`leave` / `transferOwner` / `dissolve` / `fetchActivities`）
- View：在已有 `TaskDetailView` / `TeamSpaceView` 留好"依赖区"占位 div 与 TODO；新建 `components/TaskDependencyPanel.vue`、`components/TransferOwnerDialog.vue`、`components/TeamActivityList.vue` 占位
- Router：现有路由够用，无需新增页面

### 8.4 文档

- 写出本文件 `Lab1/docs/lab3_dev_plan.md`（与 `lab2_dev_plan.md` 结构对齐）
- 在 `Lab1/docs/database.md` 追加 §Lab3 增量表段
- 在 `Lab1/docs/api.md` 追加 §Lab3 接口段
- 在 `Lab1/docs/team-rule.md` 追加"成员离开 / Owner 转让 / 团队解散 / 任务依赖 / 活动日志"行为规约
- 起草 `Lab1/docs/lab3_decisions.md`（"需求确认与设计决策"原始版，报告里抄）

---

## 9. 各分支待填充代码概览

### 9.1 `feature/backend-task-dependency`

```
backend/src/main/java/com/example/lab1/
├── service/util/DependencyGraphChecker.java                       ← DFS 检测环，输入邻接表 + 待添加边
├── service/impl/PersonalTaskDependencyServiceImpl.java            ← addDependency / removeDependency / listDependencies / blocksDone / removeAllRelations
├── service/impl/TeamTaskDependencyServiceImpl.java                ← 同上 + 校验 task / dependsOnTask 同 team
├── controller/PersonalTaskDependencyController.java               ← 3 个端点
├── controller/TeamTaskDependencyController.java                   ← 3 个端点 + requireMembership / requireAdmin
├── service/impl/TaskServiceImpl.java                              ← 改 deleteTask：先 removeAllRelations 再 delete；改 updateTask：DONE 前置校验
└── service/impl/TeamTaskServiceImpl.java                          ← 同上：deleteTask / patchStatus / updateTask 三处接入
```

要点：
1. **环检测**：以 `taskId → dependsOnTaskId` 为有向边构图；新增边 `(A, B)` 前先临时加入图，DFS 从 `B` 出发能否到 `A`，能到则环。
2. **DONE 前置校验**：查所有 `dependsOnTaskId` 对应任务 status，非 DONE 即抛 `BLOCKED_BY_DEPENDENCY(60305)`。
3. **跨 scope 拒绝**：个人依赖只允许同一 user 的 `tasks`；团队依赖只允许同一 `team_id`，否则抛 `DEPENDENCY_NOT_SAME_SCOPE(60307)`。
4. **删除清理**：在 `deleteTask` 中显式 `dependencyService.removeAllRelations(taskId)` → 返回 `DependencyImpactVO` → 写活动日志（团队任务）。

### 9.2 `feature/backend-team-lifecycle`

```
backend/src/main/java/com/example/lab1/
├── service/impl/TeamLifecycleServiceImpl.java       ← leaveTeam / transferOwner / dissolveTeam
├── service/impl/ActivityLogServiceImpl.java         ← record + listByTeam
├── service/impl/TeamServiceImpl.java (修改)         ← 强化 removeMember：事务内 unassign + 删 member + 日志
├── controller/TeamLifecycleController.java          ← 3 个端点
└── controller/TeamActivityController.java           ← GET /activities 分页
```

要点：
1. **`leaveTeam(teamId, userId, byOwner)`**：判断 role；Owner 直接抛 `OWNER_CANNOT_LEAVE(60308)`；批量 `team_tasks.assignee_id = NULL WHERE assignee_id = userId AND team_id = teamId`；删 `team_members`；写活动日志。
2. **`transferOwner(teamId, currentOwnerId, newOwnerUserId)`**：先 `requireOwner`；查目标 role 是否 ADMIN，否则抛 `TRANSFER_TARGET_NOT_ADMIN(60309)`；事务中 `currentOwner.role = ADMIN; target.role = OWNER`；写活动日志。
3. **`dissolveTeam(teamId, ownerId)`**：先 `requireOwner`；`teamRepository.deleteById(teamId)` 触发 ON DELETE CASCADE 清理 members / tasks / dependencies / activities。**注意**：活动日志在删团队前先写，不然团队没了日志也没了。
4. **`removeMember`（强化）**：事务内 unassign + 删 member + 日志。

### 9.3 `feature/frontend-task-dependency`

```
frontend/src/
├── api/dependency.js                          ← addPersonal / removePersonal / listPersonal / addTeam / removeTeam / listTeam
├── stores/dependency.js                       ← state.{personalDeps, teamDeps}; actions
├── components/TaskDependencyPanel.vue         ← 前置 / 后继列表 + 添加弹窗 + 删除按钮
├── views/TaskDetailView.vue                   ← 嵌入 TaskDependencyPanel(personal)
└── views/TeamSpaceView.vue                    ← 任务详情区嵌入 TaskDependencyPanel(team)
```

要点：DONE 受阻 → 后端 409 → 前端弹"还有 N 个前置任务未完成"；环依赖 → 后端 400 → 前端高亮提示。

### 9.4 `feature/frontend-team-lifecycle`

```
frontend/src/
├── api/team.js                       ← 增 leave / transferOwner / dissolve
├── api/activity.js                   ← listActivities
├── stores/team.js                    ← 增对应 actions；解散/离开后从 store 清掉 currentTeam
├── components/TransferOwnerDialog.vue
├── components/TeamActivityList.vue
└── views/TeamSpaceView.vue           ← 工具栏 + 活动 Tab + 未分配徽标
```

要点：
- Owner 工具栏：转让 / 解散按钮；其他角色：离开按钮
- 解散 / 离开成功后路由跳回 `/teams`
- 任务列表 `assigneeId == null` 显示"未分配"徽标

### 9.5 交付澄清与领地划分（init 阶段补充）

> 本节是 `feature/lab3-init` 完成后做交付审查时补的澄清；目的是让四个并行分支
> **不撞车、不踩边界**。所有承接分支拉取 init 后**先读本节**再开干。

#### 9.5.1 共修文件的"领地划分"

下列文件会被 2 个分支同时关注，硬性约定**只准一方动**，避免 merge 冲突：

| 文件 | 谁能改 | 谁不许改 | 为什么 |
|---|---|---|---|
| `service/impl/TaskServiceImpl.java` | `feature/backend-task-dependency` | `feature/backend-team-lifecycle` | 注入 `PersonalTaskDependencyService`、改 `deleteTask` / `updateTask` |
| `service/impl/TeamTaskServiceImpl.java` | `feature/backend-task-dependency` | `feature/backend-team-lifecycle` | 注入 `TeamTaskDependencyService` + `ActivityLogService`，改 3 个方法 |
| `service/impl/TeamServiceImpl.java` | `feature/backend-team-lifecycle` | `feature/backend-task-dependency` | 处理 `removeMember`（见 §9.5.2） |
| `controller/TeamController.java` | `feature/backend-team-lifecycle` | `feature/backend-task-dependency` | `DELETE /members/{userId}` 路由内部改委托（见 §9.5.2） |
| `views/TeamSpaceView.vue` | **两个前端分支都要改，按区域划分**：<br>`feature/frontend-task-dependency` 改任务详情侧栏（嵌入 `<TaskDependencyPanel scope="team" />`）<br>`feature/frontend-team-lifecycle` 替换 `.lab3-placeholder` div（工具栏 + 活动 Tab + 未分配徽标） | — | 两块区域物理分离，建议合 `develop` 时按"先合 dependency 再合 lifecycle"顺序减少冲突 |

#### 9.5.2 澄清 1 — `removeMember` 的统一承载

**现状**：init 阶段 `TeamServiceImpl.removeMember` 与 `TeamLifecycleService.removeMember` **同时存在**。Lab2 的 `DELETE /api/teams/{teamId}/members/{userId}` 路由仍然由 `TeamController` 调 `TeamServiceImpl.removeMember`。

**Lab3 唯一约定**：
- `feature/backend-team-lifecycle` 把所有"移除成员的副作用"（unassign 任务 + 写活动日志 + 删 `team_members` 行）**只在** `TeamLifecycleServiceImpl.removeMember` 实现一次；
- 同分支顺手把 `TeamController.removeMember` 路由内部改成 `teamLifecycleService.removeMember(...)`；
- 删除（或留空）`TeamServiceImpl.removeMember` 旧实现，使其只剩简单委托或彻底移除。
- 这样 leave / 移除两条入口共用同一段事务代码，避免两份独立实现走偏。

#### 9.5.3 澄清 2 — Service 间注入由承接分支自行追加

`TaskServiceImpl` / `TeamTaskServiceImpl` 当前**没有**注入 `*TaskDependencyService` / `ActivityLogService`。承接分支需要：
1. 在构造器参数加上对应 Service；
2. 字段加 `private final`；
3. 在 `deleteTask` / `updateTask` / `patchStatus` 三个方法插入调用点。

整个改动**只在 `feature/backend-task-dependency`**。`feature/backend-team-lifecycle` **不要碰**这两个文件。

#### 9.5.4 澄清 3 — 前端 store actions 已实现，不是占位

`stores/dependency.js` 与 `stores/team.js` 中 Lab3 新增的 actions（`leaveTeam` / `transferOwner` / `dissolveTeam` / `fetchActivities` / `addPersonal` / `addTeam` 等）在 init 阶段**已直接实现**（最薄封装：调 API + 更新 state），承接前端分支可以直接调用。两个前端分支只需要：
- 把 view 里的 `<!-- TODO: Lab3 -->` 占位 div 替换为真实组件；
- 把 component 占位（3 个 `.vue`）填出交互细节；
- 如发现 store action 不够用再扩展。

#### 9.5.5 澄清 4 — `schema.sql` 与 JPA 自动建表的精度差异

`spring.jpa.hibernate.ddl-auto=update` 自动建表时，`@CreationTimestamp` 标注的列会落成 `datetime(6)`（微秒），而 `schema.sql` 写的是 `DATETIME`（秒）。两者**不冲突，不需要改**——但承接分支若手动跑了 `schema.sql` 再起 Spring Boot，会看到 Hibernate 多打一次 `ALTER TABLE` 日志，**属于正常**。

> **推荐做法**：开发期靠 `ddl-auto=update` 自动建表，`schema.sql` 仅作文档与 SQL 评审用。

#### 9.5.6 各分支拉取后的"自检 3 步"

```bash
# 1) 编译应当 0 error
cd backend && mvn -DskipTests test-compile

# 2) 找到自己分支要碰的所有 TODO 锚点（精确到行）
grep -rn "TODO: Lab3 - feature/<your-branch-name>" backend/src/main/java
grep -rn "TODO: Lab3"                                  frontend/src

# 3) 找到自己负责的测试空壳，准备写用例
grep -rl "@Disabled.*Lab3 - feature/<your-branch-name>" backend/src/test
```

完成开发后，去掉对应 `@Disabled` 注解 + 落实 Javadoc 列出的所有用例。

---

## 10. 质量与防御性 Checklist（沿用 Lab2，重点项）

- [ ] DTO 全部加 `@NotNull` / `@NotBlank` / `@Positive`
- [ ] 后端校验：环依赖（在 `DependencyGraphChecker` 中）、跨团队 / 跨 scope 依赖、自依赖（`task_id != depends_on`）
- [ ] Owner 不能对自己 transfer / leave；Admin 不能 transferOwner；目标 Admin 必须存在于团队；事务保证角色对调原子性
- [ ] `requireMembership` 在每个团队接口入口生效（包括解散后访问该团队任意接口都应返回 404）
- [ ] 删除任务、解散团队、移除成员、转让所有权均在 `@Transactional` 内
- [ ] `GlobalExceptionHandler` 映射 60305→409、60306/60307/60309→400、60308→403、60404→404
- [ ] 至少 1 个 Service 单测 + 1 个 Controller 单测覆盖 Lab3 新增业务规则；环检测必测；DONE 阻塞必测
- [ ] CodeArts 致命=0、严重=0
- [ ] 至少 2 个类 public 方法有 Javadoc（推荐 `*TaskDependencyService` + `TeamLifecycleService`）

---

## 11. 报告必需材料 Checklist

- [ ] 1 张合并请求截图（源 / 目标分支 + Commits）
- [ ] 每位成员最近 5 条 Commit 截图
- [ ] 2 张 Javadoc 截图
- [ ] 1 张 CodeArts 质量门禁通过截图
- [ ] 1 张参数校验代码截图（如 `AddDependencyRequest` 的 `@NotNull`）
- [ ] 1 张异常包装截图（`GlobalExceptionHandler` 兜底分支）
- [ ] 几张错误 API 调试截图（环依赖 400、阻塞 409、解散后 404、Owner 直接 leave 403）
- [ ] 1 张 Service 层单测代码截图
- [ ] 1 张 Controller 层单测代码截图
- [ ] **新增**：需求确认与设计决策章节（覆盖删除策略 / 离开策略 / Owner 策略 / 活动日志）

---

## 12. 端到端验证

1. 启动 backend（`mvn spring-boot:run`）+ frontend（`npm run dev`），用两个浏览器分别登录 Owner 和 Member。
2. **依赖**：创建任务 A、B；为 B 添加依赖 A；试图把 B 设为 DONE 应阻塞（409）；A → DONE 后 B 可 DONE。
3. **环检测**：A 依赖 B，再试图 B 依赖 A 应返回 400。
4. **删除清理**：A 被 B 依赖时删除 A，B 应保留但依赖列表为空。
5. **成员离开**：Member 调 leave 后任务自动 unassign；Member 端再访问该团队接口返回 403/404。
6. **Owner 转让**：Owner 不能直接 leave；transferOwner 给一个 Admin 后两人角色互换；原 Owner 不能再调 Owner-only。
7. **解散**：Owner 调 `DELETE /api/teams/{id}` 后所有成员 my-teams 不再有该团队，my-tasks 不含该团队任务，相关接口 404。
8. **活动日志**：以上每步操作后查 `GET /api/teams/{id}/activities` 验证条目（解散后该接口本身 404）。
9. **回归**：跑全套现有单测（`mvn test`）+ 抽测 Lab1/Lab2 核心功能。

---

## 13. 角色与权限矩阵增量

| 操作 | Member | Admin | Owner |
|---|:---:|:---:|:---:|
| 查看团队任务依赖 | ✅ | ✅ | ✅ |
| 添加 / 删除团队任务依赖 | ❌ | ✅ | ✅ |
| 主动离开团队 | ✅ | ✅ | ❌（须先 transfer） |
| 转让 Owner | ❌ | ❌ | ✅ |
| 解散团队 | ❌ | ❌ | ✅ |
| 查看团队活动日志 | ✅ | ✅ | ✅ |

---

## 14. 最终交付（待用户批准后才执行）

- 本文件 `Lab1/docs/lab3_dev_plan.md` 即开发计划（结构与 `lab2_dev_plan.md` 对齐）。
- 不在本计划阶段动其他文件，所有真实代码改动留到组长在 `feature/lab3-init` 分支正式启动时执行。
- 报告"需求确认与设计决策"章节以 `Lab1/docs/lab3_decisions.md` 为底稿，由组长在 `feature/lab3-integration` 阶段定稿。
