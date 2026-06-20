# Lab4 开发方案（第 4 组）

> 基础前提：在已完成的 Lab1（个人任务）+ Lab2（团队 / 角色 / 团队任务）+ Lab3（任务依赖 / 团队生命周期 / 团队活动日志）代码库上继续**受控演化**  
> 包名约定：继续保留 `com.example.lab1`，不做大规模重命名  
> 第一版截止时间：**2026-06-12 23:59**  
> 最终版截止时间：**2026-06-26 23:59**

---

## 1. Lab4 定位与总体策略

Lab4 的重点不再是继续堆叠复杂业务功能，而是把前 3 次实验积累出的系统做成一个更接近**可交付软件项目**的版本。核心关注点从“有没有功能”转向：

1. **任务操作是否可追踪**：谁在什么时候改了什么；
2. **权限是否可解释**：谁能看日志，谁不能看；
3. **回归是否可验证**：Lab4 不能破坏 Lab1~Lab3 的旧功能；
4. **开发过程是否真实**：Git 历史、测试用例、AI 协作记录都要完整。

因此，本次 Lab4 的总体策略是：

- 在 **Lab3 现有代码基础上增量扩展**，不重写系统；
- 以前几次实验“**双表隔离 + 统一权限服务 + Service 层承接业务逻辑**”的演化思路继续推进；
- 优先完成 **任务操作日志 + 日志查看 + 自动化测试 + 验收材料**；
- **开放增强功能暂不排期**，等基础功能、权限和测试稳定后再决定是否加分实现。

---

## 2. 评分结构与本次核心目标

| 类别 | 关键目标 |
|---|---|
| 功能实现 | 个人任务 / 团队任务的操作日志写入；任务详情页查看日志；权限控制正确；删除任务等特殊情况处理合理 |
| 测试与回归 | 至少 12 条验收测试用例；至少 4 条有截图；至少 1 个单元测试 + 1 个接口测试 + 1 个越权测试 + 1 个回归测试 |
| 工程质量 | 日志逻辑职责清晰；避免 Controller 膨胀；Git 历史与 tag 规范；README / 测试说明可交付 |
| AI 协作与设计说明 | 至少 2 条用户故事及验收标准；日志设计决策；增量影响分析；AI 使用与人工修正记录 |

**Lab4 本组核心目标**：

1. 完成**至少 4 类**任务操作日志；
2. 在前端完成**个人任务详情页**与**团队任务详情抽屉**的日志展示；
3. 保证后端权限校验到位，不能只靠前端隐藏按钮；
4. 用自动化测试和测试用例表证明 Lab4 没有破坏 Lab1~Lab3。

---

## 3. 本组建议实现范围

### 3.1 第一版（`lab4-v1`）必须完成

根据课程要求，第一版只要求从所选日志类型中先完成至少 2 类。结合当前代码基础与风险控制，本组第一版建议优先落地以下两类：

1. **创建任务生成日志**
2. **修改任务状态生成日志**

同时完成：

- 个人任务日志查询接口雏形；
- 团队任务日志查询接口雏形；
- 前端日志区域占位与空态展示；
- 至少 **6 条**测试用例设计表；
- 合并到主分支并打 `lab4-v1` tag。

### 3.2 最终版（`lab4-final`）目标范围

最终版建议将日志类型扩展到以下 4 类作为基础保底：

1. **创建任务**
2. **修改任务基本信息**（标题 / 描述 / 优先级 / 截止时间）
3. **修改任务状态**
4. **修改任务负责人**（团队任务）

若时间允许，再补 2 类加分型日志：

5. **新增 / 删除任务依赖** — ✅ 团队任务侧已实现（`TeamTaskDependencyServiceImpl`）
6. **删除任务** — ✅ 团队任务侧已实现（`TASK_DELETED`）

> 说明：  
> - 「成员离开 / 被移除导致任务 unassign」—— ✅ 团队任务侧已实现（`TeamLifecycleServiceImpl` → `TASK_UNASSIGNED_BY_MEMBER_LEAVE`）。  
> - 个人任务侧的 final 增量（基本信息 / 删除 / 依赖日志）由成员 B 负责，与团队侧并行推进。

---

## 4. Lab4 核心用户故事（草案）

### 用户故事 1

作为个人任务的拥有者，我希望在任务详情页看到最近的操作记录，以便确认任务是什么时候被创建、修改和完成的。

**验收标准**

- 当个人任务被创建、更新或修改状态后，系统写入一条对应日志；
- 任务详情页按时间倒序展示最近日志；
- 非该任务拥有者无法通过接口查看该任务日志。

### 用户故事 2

作为团队任务的负责人或团队成员，我希望查看任务的变更历史，以便理解任务状态、负责人或依赖为什么发生变化。

**验收标准**

- 有权限的团队成员能够查看该团队任务的最近日志；
- 日志能展示“谁在什么时候做了什么”；
- 非团队成员或无权访问该任务的用户不能通过接口读取日志；
- 当负责人发生变更时，日志能说明原负责人和变更后的负责人。

---

## 5. 关键设计决策

### 5.1 日志建模：继续采用“个人 / 团队双表隔离”

沿用 Lab2 的“个人任务表 `tasks` 与团队任务表 `team_tasks` 分离”思路，Lab4 日志也建议分成两张表：

- `personal_task_logs`
- `team_task_logs`

而不是直接硬合为一张大表。原因：

1. 与已有数据模型一致，便于理解和答辩；
2. 权限判断天然不同：个人任务看 owner，团队任务看 membership；
3. 不需要在每次查询时反复区分 scope，降低越权风险；
4. 实现上更贴合现有 `TaskServiceImpl` / `TeamTaskServiceImpl` 的双轨结构。

同时在 Service / DTO / VO 层尽量复用抽象，避免纯复制粘贴。

### 5.2 日志保留策略：日志表不随任务删除级联清空

为满足“删除任务后仍能合理保留必要日志信息”的要求，日志表中不应简单依赖 `ON DELETE CASCADE` 跟着任务一起删掉。

建议策略：

- 日志表保存 `task_id` 数值，但**不对任务表做级联删除外键**；
- 保存必要快照字段：
  - `task_title_snapshot`
  - `actor_name_snapshot`
  - `summary`
  - `detail_json`
- 团队日志额外保存 `team_id`，用于后续按团队做权限判断。

这样即使任务被删除，删除前的创建 / 修改 / 删除日志仍可保留。

### 5.3 记录内容：摘要 + 结构化细节，而不是整任务快照

每条日志至少包含：

- 操作人 ID
- 操作人用户名快照
- 操作类型
- 操作对象类型
- 任务 ID
- 所属范围（个人 / 团队 / 团队 ID）
- 简要摘要 `summary`
- 结构化细节 `detail_json`
- 创建时间

本组建议：

- `summary` 用于前端直接展示“谁在什么时候做了什么”；
- `detail_json` 用于保留 `before / after` 等结构化数据，便于后续扩展；
- 不保存整任务快照，避免冗余过大，也避免泄露不必要字段。

### 5.4 日志写入位置：放在 Service 层，不散落在 Controller

日志逻辑应跟随真实业务写操作落在 Service 层：

- `TaskServiceImpl`
- `TeamTaskServiceImpl`
- `PersonalTaskDependencyServiceImpl`
- `TeamTaskDependencyServiceImpl`
- `TeamLifecycleServiceImpl`（如实现“成员离开导致负责人变化”日志）

Controller 只负责：

- 获取当前用户 ID；
- 参数校验；
- 调用 Service；
- 返回结果。

### 5.5 日志一致性：核心任务操作与日志写入同事务提交

对于本次要求覆盖的 4 类核心日志，建议采用：

- **主业务成功 + 日志成功**：事务提交；
- **日志写入失败**：整笔事务回滚。

原因：

1. Lab4 的核心就是“可追踪”，业务成功但无日志会导致系统状态不可解释；
2. 当前项目是单体 + 单库结构，事务一致性成本低；
3. 答辩时容易说明设计逻辑：核心变更必须可追踪。

### 5.6 日志可见性：普通用户只能读，不能改、不能删

普通用户不应拥有修改或删除日志的能力。Lab4 不需要暴露任何“删除日志”“编辑日志”的接口。

### 5.7 安全约束

- 操作人以 `CurrentUserIdProvider` / 当前认证上下文为准；
- 不能信任前端上传的 `actorId`、`userId`；
- 日志中不得写入密码、Cookie、JWT、Token 等敏感信息；
- 接口权限必须后端兜底。

---

## 6. 数据库与接口增量设计

### 6.1 新增表（规划层面）

#### `personal_task_logs`

建议字段：

- `id`
- `task_id`
- `owner_user_id`
- `actor_id`
- `actor_name_snapshot`
- `action_type`
- `target_type`
- `summary`
- `detail_json`
- `task_title_snapshot`
- `created_at`

索引建议：

- `(task_id, created_at DESC)`
- `(owner_user_id, created_at DESC)`

#### `team_task_logs`

建议字段：

- `id`
- `team_id`
- `task_id`
- `actor_id`
- `actor_name_snapshot`
- `action_type`
- `target_type`
- `summary`
- `detail_json`
- `task_title_snapshot`
- `created_at`

索引建议：

- `(team_id, task_id, created_at DESC)`
- `(team_id, created_at DESC)`

### 6.2 建议枚举 / 常量

建议新增清晰枚举，避免魔法字符串：

- `TASK_CREATED`
- `TASK_UPDATED`
- `TASK_STATUS_CHANGED`
- `TASK_ASSIGNEE_CHANGED`
- `TASK_DEPENDENCY_ADDED`
- `TASK_DEPENDENCY_REMOVED`
- `TASK_DELETED`
- `TASK_UNASSIGNED_BY_MEMBER_LEAVE`

### 6.3 建议查询接口

```
GET /api/tasks/{taskId}/logs
GET /api/teams/{teamId}/tasks/{taskId}/logs
```

查询参数建议：

- `limit`：默认 20，最大 100

权限约定：

- 个人任务日志：只有任务拥有者可读；
- 团队任务日志：当前仍属于该团队、且有权查看该任务的用户可读；
- 无权限：返回合理错误，不能只隐藏前端按钮。

---

## 7. 增量影响分析

| Lab4 改动 | 影响的旧逻辑 | 为什么要改 | 如何验证无回退 |
|---|---|---|---|
| 新增个人任务日志 | `TaskServiceImpl` 的 create / update / delete | 个人任务历史需可追踪 | 执行个人任务 CRUD 回归 + 日志生成测试 |
| 新增团队任务日志 | `TeamTaskServiceImpl` 的 create / update / patchStatus / delete | 团队任务关键修改要可解释 | 执行团队任务 CRUD + 状态流转 + 日志接口测试 |
| 新增依赖变更日志（可选） | `PersonalTaskDependencyServiceImpl` / `TeamTaskDependencyServiceImpl` | 依赖变化属于关键业务事件 | 测试添加 / 删除依赖时日志是否正确 |
| 新增负责人变化日志 | `TeamTaskServiceImpl` / `TeamLifecycleServiceImpl` | 团队任务责任变化需要可追踪 | 测试手动改负责人、成员离队导致 unassign |
| 新增日志查询接口 | 任务详情页 / 团队任务抽屉 | 前端要能展示最近日志 | 测试个人任务、团队任务、越权访问 |
| 新增日志前端组件 | `TaskDetailView.vue` / `TeamSpaceView.vue` | 提供可视化交付能力 | 手工验收 + 页面空态 / 错误态验证 |
| 新增测试与文档 | README / 测试说明 / 实验报告材料 | Lab4 强调可验证性 | `mvn test` + 用例表 + 截图 |

---

## 8. 分支策略与分工建议

### 8.1 总体分支规划

建议沿用前两次实验的“组长 init + 多分支并行 + integration 收口”模式：

- `feature/lab4-init`
- `feature/backend-personal-task-log`
- `feature/backend-team-task-log`
- `feature/frontend-task-log`
- `feature/lab4-quality`
- `feature/lab4-integration`

### 8.2 组长：`feature/lab4-init` + `feature/lab4-integration`

**职责**

- 初始化 Lab4 骨架；
- 锁定 API 契约、日志模型与分支边界；
- **主责测试用例设计与维护**，统一组织 Lab1~Lab4 的回归覆盖范围；
- 更新文档；
- 最终联调、质量门禁、tag、README、报告材料收口。

#### `feature/lab4-init` 需要完成的内容

**后端骨架**

- `backend/src/main/resources/schema.sql`
  - 追加 `personal_task_logs`
  - 追加 `team_task_logs`
- `backend/src/main/java/com/example/lab1/`
  - `entity/TaskLogAction.java`
  - `entity/TaskLogTargetType.java`
  - `entity/PersonalTaskLog.java`
  - `entity/TeamTaskLog.java`
  - `repository/PersonalTaskLogRepository.java`
  - `repository/TeamTaskLogRepository.java`
  - `dto/TaskLogVO.java`
  - `service/TaskOperationLogService.java`
  - `service/impl/TaskOperationLogServiceImpl.java`（完成日志表基础读写与权限兜底）
  - `controller/PersonalTaskLogController.java`
  - `controller/TeamTaskLogController.java`
- 必要时补充枚举 / 常量文件，统一日志类型命名

**前端骨架**

- `frontend/src/api/taskLog.js`
- `frontend/src/stores/taskLog.js`
- `frontend/src/components/TaskLogList.vue`
- 在
  - `frontend/src/views/TaskDetailView.vue`
  - `frontend/src/views/TeamSpaceView.vue`
  中接入“操作记录”区域挂载点

**测试骨架**

- `src/test/java/com/example/lab1/service/TaskOperationLogServiceImplTest.java`
- `src/test/java/com/example/lab1/controller/PersonalTaskLogControllerWebTest.java`
- `src/test/java/com/example/lab1/controller/TeamTaskLogControllerWebTest.java`

**文档骨架**

- 新建 `docs/lab4_dev_plan.md`
- 建立并维护 `docs/lab4_test_cases.md`（原始测试用例表，由组长主责）
- 预留 `docs/lab4_ai_notes.md`（AI 使用记录原始素材）
- 更新 `docs/api.md`（锁定日志查询接口）
- 更新 `docs/database.md`（锁定日志表结构）

#### `feature/lab4-integration` 负责内容

- 合并各功能分支；
- 统一收口测试用例编号、截图映射和实际结果；
- 跑回归测试；
- 修复字段对齐与异常处理；
- 更新 `README.md`、后端 / 前端说明；
- 整理 `lab4-v1` / `lab4-final` 前的提交收口。

### 8.3 成员 B：`feature/backend-personal-task-log`

**职责**

- 个人任务日志查询与写入；
- 接入 `TaskServiceImpl`；
- 个人任务日志的单测 / 接口测试。

**主要文件**

- `service/impl/TaskOperationLogServiceImpl.java`（个人任务日志写入接入部分）
- `controller/PersonalTaskLogController.java`
- `service/impl/TaskServiceImpl.java`
- 如最终版做依赖日志，则修改 `service/impl/PersonalTaskDependencyServiceImpl.java`
- `backend/src/test/java/com/example/lab1/service/TaskOperationLogServiceImplTest.java`
- `backend/src/test/java/com/example/lab1/controller/PersonalTaskLogControllerWebTest.java`

**阶段目标**

1. 第一版先完成：
   - 创建个人任务写日志
   - 修改个人任务状态写日志
   - `GET /api/tasks/{taskId}/logs`
2. 最终版补齐：
   - 修改基本信息日志
   - 删除任务日志
   - 个人任务依赖变更日志（可选）
   - 完善个人任务日志单测与接口测试

### 8.4 成员 C：`feature/backend-team-task-log`

**职责**

- 团队任务日志查询与写入；
- 接入 `TeamTaskServiceImpl`；
- 如需要，扩展到 `TeamLifecycleServiceImpl` 处理成员离队导致负责人变化的日志；
- 团队任务日志测试。

**主要文件**

- `service/impl/TaskOperationLogServiceImpl.java`（`recordTeamTaskAction` / `listTeamTaskLogs`）
- `controller/TeamTaskLogController.java`
- `service/impl/TeamTaskServiceImpl.java`（`createTask`、`patchStatus`、`updateTask` 写日志接入）

**阶段目标**

1. **第一版（已完成，`feature/backend-team-task-log`）**：
   - ✅ 创建团队任务写日志（`TASK_CREATED`，与创建同事务）
   - ✅ 修改团队任务状态写日志（`TASK_STATUS_CHANGED`，`patchStatus` / `updateTask`，仅状态变化时写入）
   - ✅ `GET /api/teams/{teamId}/tasks/{taskId}/logs`（成员可读，`requireMembership` + 任务归属校验）
2. **最终版（已完成，`feature/backend-team-task-log`）**：
   - ✅ 修改基本信息日志（`TASK_UPDATED`，`PUT` 改标题 / 描述 / 优先级 / 截止时间）
   - ✅ 修改负责人日志（`TASK_ASSIGNEE_CHANGED`，Admin `PUT` 改 `assigneeId`）
   - ✅ 删除任务日志（`TASK_DELETED`，Admin/Owner `DELETE`；与 Lab3 `team_activities` 分工：依赖清理摘要仍写活动流）
   - ✅ 依赖变更 / 成员离队 unassign 日志（`TASK_DEPENDENCY_*`、`TASK_UNASSIGNED_BY_MEMBER_LEAVE`）
   - ✅ 上述场景的接口与集成测试

#### 8.4.2 final 自动化测试（backend）

| 类型 | 测试类 |
|---|---|
| 全场景集成 | `Lab4TeamTaskLogFinalIntegrationTest`（全 action 串联、删后查询、离队 unassign、边界、越权、红灯） |
| final 越权 | `Lab4TeamTaskLogFinalUnauthorizedAccessTest`（写路径拒绝不产生日志、多日志后读越权） |
| Lifecycle 单元 | `TeamLifecycleServiceImplTest`（无指派不写日志、Owner 离队不写日志、红灯） |
| Dependency 单元 | `TeamTaskDependencyServiceImplTest.DependencyOperationLog` + `RedLight` |
| Controller Web | `TeamTaskLogControllerWebTest.FinalLogActionSerialization` |
| Controller 集成 | `TeamTaskLogControllerIntegrationTest.FinalLogTypesViaHttp` |
| 分场景集成 | `Lab4TeamTaskBasicInfoLogIntegrationTest`、`Lab4TeamTaskAssigneeLogIntegrationTest`、`Lab4TeamTaskDeleteLogIntegrationTest`、`Lab4TeamTaskDependencyAndLeaveLogIntegrationTest` |
| Service 单元 | `TeamTaskServiceImplTest`（Lab4 嵌套：BasicInfo / Assignee / Delete / Errors / RedLight） |

运行 final 相关子集：

```bash
cd backend && mvn -Dtest=Lab4TeamTaskLogFinal*,TeamTaskLogController*,TeamLifecycleServiceImplTest,TeamTaskDependencyServiceImplTest test
```

#### 8.4.3 成员 C 收口状态（2026-06-14）

| 项目 | 状态 |
|---|---|
| 功能范围 | §8.4 v1 + final 全部 action 已接入 |
| 写日志入口 | `TeamTaskServiceImpl`、`TeamTaskDependencyServiceImpl`、`TeamLifecycleServiceImpl` |
| 自动化测试 | 单元 / 集成 / Controller / 越权 / 红灯（`@Disabled`）已覆盖，见 §8.4.2 |
| 后端回归 | 全量 `mvn test` 通过（518 用例，26 个红灯跳过） |
| 远端静态检查 | 华为云 CodeCheck 已通过 |
| 分支状态 | `feature/backend-team-task-log` 开发阶段结束，待合并 `develop` / 联调 |

**文档同步（final）**：`docs/api.md` §Lab4 团队写入/查询、`docs/database.md` §15.2、`docs/lab4_test_cases.md` §8、`README.md` / `backend/README.md` Lab4 说明。

#### 8.4.1 v1 实现摘要（与代码一致）

| 项目 | 说明 |
|---|---|
| 写日志入口 | `TeamTaskServiceImpl`（CRUD 日志）+ `TeamTaskDependencyServiceImpl`（依赖）+ `TeamLifecycleServiceImpl`（离队 unassign） |
| 读日志入口 | `TeamTaskLogController.list` → `TaskOperationLogServiceImpl.listTeamTaskLogs` |
| 操作人 | `CurrentUserIdProvider.currentUserId()`，不信任请求体 |
| 事务 | `createTask`、`patchStatus`、`updateTask`、`deleteTask` 均 `@Transactional`，任务与日志同事务 |
| 查询权限 | 先 `requireMembership(teamId, userId)`，再 `findByIdAndTeamId(taskId, teamId)` |
| 越权 | 非成员 → `60301` / HTTP 403；跨团队 taskId → `60402` / HTTP 404 |
| 分页 | `limit` 默认 20，最大 100；`limit <= 0` 按 20 处理 |

**v1 自动化测试（backend）**

| 类型 | 测试类 |
|---|---|
| Service 单元 | `TaskOperationLogServiceImplTest`（`ListTeamTaskLogs`）、`TeamTaskServiceImplTest`（Lab4 嵌套类） |
| Controller Web | `TeamTaskLogControllerWebTest` |
| Service 集成 | `TeamTaskCreateLogIntegrationTest`、`TeamTaskLogQueryIntegrationTest`、`Lab4TeamTaskBasicInfoLogIntegrationTest`、`Lab4TeamTaskAssigneeLogIntegrationTest`、`Lab4TeamTaskDeleteLogIntegrationTest`、`Lab4TeamTaskDependencyAndLeaveLogIntegrationTest` |
| Controller 集成 | `TeamTaskLogControllerIntegrationTest` |
| v1 端到端 | `Lab4TeamTaskLogV1IntegrationTest`、`Lab4TeamTaskLogV1UnauthorizedAccessTest` |
| 冒烟 | `Lab4TeamTaskLogV1SmokeTest`（`@Tag("smoke")`） |

运行冒烟：`mvn -Dtest=Lab4TeamTaskLogV1SmokeTest test`

**文档同步**：v1 完成后已更新 `docs/api.md` §Lab4（团队写入/查询/error）、`docs/database.md` §15.2、`docs/lab4_test_cases.md` §8；final 完成后见 §8.4.3。

### 8.5 成员 D：`feature/frontend-task-log`

**职责**

- 完成日志展示组件；
- 接入个人任务详情页与团队任务详情抽屉；
- 做空态、加载态、无权限错误提示；
- 配合截图验收。

**主要文件**

- `frontend/src/api/taskLog.js`
- `frontend/src/stores/taskLog.js`
- `frontend/src/components/TaskLogList.vue`
- `frontend/src/views/TaskDetailView.vue`
- `frontend/src/views/TeamSpaceView.vue`

**实现要求**

- 日志倒序展示；
- 每条日志能看懂“谁在什么时候做了什么”；
- 无日志时显示“暂无操作记录”；
- 接口 403 / 404 时给出合理提示，不出现空白报错。
- 保持当前 init 阶段的“空日志可展示、后续接写日志即生效”的前端结构。

### 8.6 成员 E：`feature/lab4-quality`

**职责**

- 协助组长补自动化测试；
- 协助组长组织回归测试、截图材料、README 中的测试说明；
- 协助整理 AI 协作记录与实验报告素材。

**主要产出**

- 配合维护 `docs/lab4_test_cases.md`
- 协助维护 `docs/lab4_ai_notes.md`
- 至少 4 条可验证截图
- 自动化测试补充：
  - 一个业务层单元测试
  - 一个日志接口测试
  - 一个无权限异常测试
  - 一个 Lab1~Lab3 回归测试

### 8.7 文件归属边界（init 后全员遵守）

| 分支 | 负责人 | 主要文件归属 | 说明 |
|---|---|---|---|
| `feature/lab4-init` / `feature/lab4-integration` | 组长 | `schema.sql`、日志实体/仓储/VO/Service/Controller 骨架、`taskLog` 前端骨架、`docs/lab4_dev_plan.md`、`docs/lab4_test_cases.md`、`docs/lab4_ai_notes.md`、`docs/api.md`、`docs/database.md` | 只做初始化、契约锁定与最终收口 |
| `feature/backend-personal-task-log` | 成员 B | `TaskServiceImpl.java`、`PersonalTaskDependencyServiceImpl.java`、`TaskOperationLogServiceImpl.java`（个人任务接入段）、`PersonalTaskLogControllerWebTest.java`、`TaskOperationLogServiceImplTest.java` | 负责个人任务日志落点 |
| `feature/backend-team-task-log` | 成员 C | `TeamTaskServiceImpl.java`、`TeamTaskDependencyServiceImpl.java`、`TeamLifecycleServiceImpl.java`（unassign 段）、`TaskOperationLogServiceImpl.java`（团队段）、`TeamTaskLogController.java`、§8.4.2 所列测试类 | **v1 + final 已完成**（2026-06-14 收口，华为云静态检查通过） |
| `feature/frontend-task-log` | 成员 D | `frontend/src/api/taskLog.js`、`frontend/src/stores/taskLog.js`、`frontend/src/components/TaskLogList.vue`、`TaskDetailView.vue`、`TeamSpaceView.vue` | 负责日志展示与前端交互 |
| `feature/lab4-quality` | 成员 E | `docs/lab4_test_cases.md`、`docs/lab4_ai_notes.md`、相关测试补充文件、README 测试说明素材 | 负责测试材料、截图和质量收口配合 |

**建议配合组长把 12 条测试用例先按类别分桶**

- Lab1 回归：2 条
- Lab2 回归：2 条
- Lab3 回归：3 条
- Lab4 日志：3 条
- 异常 / 边界：2 条

---

## 9. 集成顺序建议

### 第一阶段：初始化（2026-06-01 ~ 2026-06-03）

- 组长完成 `feature/lab4-init`
- 锁定日志表、接口、VO、组件挂载点
- 创建所有分支并分配责任

### 第二阶段：并行开发（2026-06-03 ~ 2026-06-09）

- 成员 B / C：后端个人、团队日志并行
- 成员 D：前端组件与页面接入并行
- 组长：测试用例表先出第一版
- 成员 E：协助搭建自动化测试骨架与截图清单

### 第三阶段：第一版收口（2026-06-10 ~ 2026-06-12）

- 合并后端日志基础能力（个人 + 团队）
- 合并前端日志展示基础能力
- 确认已完成至少 2 类日志（团队侧 v1：`feature/backend-team-task-log` 三项能力 + 自动化测试已就绪）
- 由组长收口并产出至少 6 条测试用例设计
- 打 `lab4-v1`

### 第四阶段：讲评后优化（2026-06-15 ~ 2026-06-22）

- 补齐剩余 2 类基础日志
- 修复讲评和自测发现的问题
- 补自动化测试与截图
- 完善 README / 报告素材 / AI 记录

### 第五阶段：最终版收口（2026-06-23 ~ 2026-06-26）

- 全量回归测试
- 检查 Git 历史、MR、tag、质量门禁
- 打 `lab4-final`

---

## 10. 测试策略

### 10.1 测试职责分工

本次 Lab4 的测试相关职责统一如下：

- **组长主责**：
  - 设计、编号并维护全部验收测试用例；
  - 决定 Lab1~Lab4 的回归覆盖范围；
  - 组织用例执行进度与截图对应关系；
  - 在联调完成后，统一使用**浏览器控制台**执行手工验收测试；
  - 在 `lab4-v1` 前先完成 6 条，在 `lab4-final` 前补齐到 12 条以上；
  - 把测试用例表、自动化测试结果和实验报告中的“实际结果”保持一致。
- **后端成员配合**：
  - 为各自负责的日志接口和 Service 补自动化断言；
  - 提供异常场景复现步骤与接口返回截图。
- **前端成员配合**：
  - 配合提供页面操作截图、空态 / 错误态展示截图；
  - 验证前端交互没有因为日志功能接入而破坏旧页面。

### 10.2 验收测试执行方式（由组长统一执行）

本组约定：**手工验收测试全部由组长在联调完成后统一执行**，执行环境以本地前端页面和浏览器开发者工具控制台为准。

执行方式建议如下：

- 对前端可直接触发的场景：先通过页面完成登录、进入对应任务 / 团队页面，再在浏览器控制台或 Network 面板辅助验证请求与响应；
- 对接口细节需要精确验证的场景：由组长在浏览器控制台使用 `fetch`、现有前端 API 封装，或直接复用页面操作后查看控制台 / Network 返回结果；
- 对无权限、异常和边界场景：优先通过浏览器控制台直接发起请求，便于保留请求参数、响应体和错误码截图；
- 所有截图证据统一由组长留档，并映射到测试用例编号。

这样安排的好处是：

1. 执行口径统一，避免不同组员测试步骤不一致；
2. 截图格式统一，便于实验报告整理；
3. 能同时展示“前端交互结果 + 后端接口返回”，更适合答辩说明。

### 10.3 验收测试用例总表（由组长维护）

> 用例表建议字段：`用例编号 / 测试目标 / 前置条件 / 操作步骤 / 预期结果 / 实际结果 / 证据截图编号`

以下测试用例建议直接进入 `docs/lab4_test_cases.md`，其中前 6 条可作为 `lab4-v1` 首版用例，全部 14 条可作为最终版候选池。

| 编号 | 类别 | 测试目标 | 前置条件 | 操作步骤 | 预期结果 |
|---|---|---|---|---|---|
| TC-01 | Lab1 回归 | 验证用户可正常注册 | 系统已启动，用户名未占用 | 调用注册接口提交合法用户名和密码 | 返回成功，数据库新增用户 |
| TC-02 | Lab1 回归 | 验证用户可正常登录并恢复登录态 | 已存在合法用户 | 登录后刷新页面，调用 `/api/auth/me` | 登录成功，刷新后仍能识别当前用户 |
| TC-03 | Lab1 回归 | 验证个人任务 CRUD 未回退 | 用户已登录 | 创建个人任务，查看详情，修改，再删除 | 四类操作均成功，旧接口行为保持正确 |
| TC-04 | Lab2 回归 | 验证团队 Owner/Admin/Member 权限仍正确 | 已存在团队和 3 种角色成员 | 分别用不同角色尝试创建 / 编辑团队任务 | 仅有权限的角色成功，无权限者被拒绝 |
| TC-05 | Lab2 回归 | 验证非团队成员访问团队任务被拦截 | 存在一个非成员用户 | 非成员访问 `/api/teams/{teamId}/tasks` | 返回无权限错误，不泄露任务数据 |
| TC-06 | Lab3 回归 | 验证前置任务未完成时不能把任务设为 DONE | 已创建依赖关系 A 依赖 B，B 未完成 | 尝试将 A 改为 DONE | 返回依赖阻塞错误，状态不变 |
| TC-07 | Lab3 回归 | 验证成员离开团队后任务被自动取消指派 | 某成员是团队任务负责人 | 该成员执行离队操作 | 相关任务 `assignee` 变为 `null`，原成员失去访问权限 |
| TC-08 | Lab3 回归 | 验证团队解散后团队相关接口失效 | Owner 拥有一个团队 | Owner 解散团队，再访问团队详情 / 任务接口 | 返回团队不存在或无效访问错误 |
| TC-09 | Lab4 日志 | 验证创建个人任务会生成日志 | 用户已登录 | 创建一个个人任务，再查询 `/api/tasks/{taskId}/logs` | 返回至少 1 条创建日志，操作人为当前登录用户 |
| TC-10 | Lab4 日志 | 验证修改个人任务状态会生成日志 | 存在一个个人任务 | 将状态从 TODO 改为 DONE，再查日志 | 新增 1 条状态变更日志，含前后状态摘要 |
| TC-11 | Lab4 日志 | 验证创建团队任务会生成日志 | Admin 已登录 | 创建团队任务，再 `GET .../logs` | 返回 `TASK_CREATED`，团队成员可读 | 后端已实现 |
| TC-12 | Lab4 日志 | 验证修改团队任务负责人会生成日志 | 存在团队任务且可选新负责人 | 将负责人从 A 改为 B，再查日志 | 新增负责人变更日志，说明原负责人和新负责人 | final 已实现 |
| TC-13 | 权限异常 | 验证非拥有者不能查看个人任务日志 | 用户 A 的任务已存在，用户 B 已登录 | 用户 B 调用 `/api/tasks/{taskId}/logs` | 返回无权限或资源不存在错误 |
| TC-14 | 权限异常 | 验证非团队成员不能查看团队任务日志 | 存在团队任务，用户非该团队成员 | 调用 `/api/teams/{teamId}/tasks/{taskId}/logs` | HTTP 403，`60301`，`data` 为 null | 后端已实现 |

### 10.4 截图与证据优先级

建议至少保留以下 4 条证据截图，并在用例表中建立一一映射：

1. `TC-09`：创建个人任务后查询到首条日志；
2. `TC-10`：个人任务状态变更日志；
3. `TC-11` 或 `TC-12`：团队任务日志成功展示；
4. `TC-13` 或 `TC-14`：无权限访问日志被拒绝。

截图建议统一包含以下信息中的至少 2 类：

- 浏览器控制台中的请求代码或调用过程；
- Network 面板中的请求 URL、状态码、响应体；
- 页面上的成功提示、错误提示或日志展示区域；
- 与用例编号对应的文件名或标注。

### 10.5 自动化测试最低覆盖要求

至少完成以下 4 类自动化测试：

1. **业务层单元测试**  
   例如：任务状态变更后是否生成日志

2. **接口测试**  
   例如：`GET /api/tasks/{taskId}/logs` 或 `GET /api/teams/{teamId}/tasks/{taskId}/logs`

3. **无权限测试**  
   例如：非团队成员查看团队任务日志返回 403 / 404

4. **回归测试**  
   例如：个人任务 CRUD、团队成员权限、任务依赖 DONE 限制等旧能力仍正常

### 10.6 手工验收与截图建议

优先截以下 4 类图：

1. 创建任务后出现第一条日志
2. 修改状态后新增状态变更日志
3. 团队任务负责人变更日志
4. 无权限用户访问日志接口被拒绝

除上述内容外，建议每张截图都遵循以下规则：

1. 先在浏览器控制台执行或辅助触发测试操作；
2. 截图中尽量同时保留控制台输出 / Network 返回 与页面结果；
3. 文件名按 `TC-编号-场景说明` 命名，方便后续插入实验报告；
4. 若某条用例无法通过单张图完整证明，可拆成 `a/b` 两张连续截图。

### 10.7 第一版测试用例表建议先写的 6 条

1. `TC-03`：个人任务 CRUD 回归
2. `TC-04`：团队角色权限回归
3. `TC-09`：创建个人任务生成日志
4. `TC-10`：修改个人任务状态生成日志
5. `TC-11`：创建团队任务生成日志
6. `TC-14`：非团队成员查看团队任务日志被拒绝

### 10.8 最终版测试通过口径

最终版提交前，组长应确保以下条件全部满足：

- 用例表不少于 12 条，建议保留 14 条候选；
- 至少 4 条用例有截图或接口结果证据；
- 所有手工验收截图均由组长在联调后通过浏览器控制台 / Network 面板统一留档；
- 自动化测试包含日志功能、异常权限和旧功能回归；
- `docs/lab4_test_cases.md`、自动化测试结果、实验报告中的“实际结果”三者一致；
- 若某条用例未通过，必须在报告中解释原因、影响范围和后续修复情况。


---

## 11. Git、CodeArts 与提交要求

### 11.1 分支与提交原则

- 不能删库重建；
- 不能只有一次“完成 Lab4”的大提交；
- 每个功能分支至少保持清晰的小步提交；
- 每位成员都应有实际提交记录；
- 至少完成一次合并请求；
- 由组长统一安排 `lab4-v1` 与 `lab4-final` tag。

### 11.2 建议提交粒度

以一个典型功能分支为例，建议按以下粒度拆 commit：

1. 建表 / 实体 / Repository
2. DTO / Service 接口 / Controller 骨架
3. 核心业务实现
4. 边界与异常处理
5. 测试
6. 文档或联调修复

---

## 12. 风险点与规避策略

### 风险 1：日志设计过于理想化，导致改动面失控

**规避**：先保底做 4 类日志，不要一开始就试图覆盖所有特殊事件。

### 风险 2：日志跟任务删除一起被删掉

**规避**：日志表保留必要快照，不走简单级联删除。

### 风险 3：权限只做前端隐藏，后端漏校验

**规避**：日志查询接口统一在 Service 层校验 owner / membership。

### 风险 4：日志代码散落在 Controller，后续难维护

**规避**：集中到 `TaskOperationLogService` + 各业务 Service 写操作路径。

### 风险 5：为了赶进度忽略回归测试

**规避**：`lab4-quality` 分支从第一周就介入，不等功能完成后才补测试。

### 风险 6：为了加分去做开放增强功能，反而影响基础分

**规避**：在 `lab4-final` 前先不排期开放增强功能，只有基础能力稳定后再决定。

---

## 13. 本次 Lab4 的结论性安排

本组 Lab4 的执行原则可以概括为：

1. **先搭框架，再并行开发**：组长先完成 `feature/lab4-init`
2. **先保底，再扩展**：先做 4 类基础任务日志，不盲目追求全覆盖
3. **先保证权限，再做界面**：日志接口的后端校验优先级高于前端展示
4. **先完成 v1，再追求 final 优化**：`2026-06-12` 前先达到课程最低要求
5. **先保证回归，再考虑加分项**：Lab4 不允许把 Lab1~Lab3 做坏

如果执行顺利，本组最终版本应能清楚展示：

- 任务的关键操作可追踪；
- 日志权限控制正确；
- 前后端交付链条完整；
- 测试与 AI 协作记录能够支撑答辩与验收。

**成员 C（团队任务操作日志）**：截至 2026-06-14，后端 v1 + final 功能与自动化测试均已落地，`feature/backend-team-task-log` 开发阶段结束；后续由组长合并分支并组织与前端（成员 D）联调验收。
