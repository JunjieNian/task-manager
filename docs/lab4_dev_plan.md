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

5. **新增 / 删除任务依赖**
6. **删除任务**

> 说明：  
> - “成员离开 / 被移除导致任务归属变化”是很好的加分日志，但牵涉 `TeamLifecycleServiceImpl`，建议排在完成前 4 类之后。  
> - “团队解散后任务状态或访问方式变化”不是本次优先实现项，避免为追求完整性引入不必要风险。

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
- 更新文档；
- 最终联调、质量门禁、tag、README、报告材料收口。

#### `feature/lab4-init` 需要完成的内容

**后端骨架**

- `backend/src/main/resources/schema.sql`
  - 追加 `personal_task_logs`
  - 追加 `team_task_logs`
- `backend/src/main/java/com/example/lab1/`
  - `entity/PersonalTaskLog.java`
  - `entity/TeamTaskLog.java`
  - `repository/PersonalTaskLogRepository.java`
  - `repository/TeamTaskLogRepository.java`
  - `dto/TaskLogVO.java`
  - `service/TaskOperationLogService.java`
  - `service/impl/TaskOperationLogServiceImpl.java`（先写骨架）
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
  中预留“操作记录”区域或组件挂载点

**测试骨架**

- `src/test/java/com/example/lab1/service/TaskOperationLogServiceImplTest.java`
- `src/test/java/com/example/lab1/controller/PersonalTaskLogControllerWebTest.java`
- `src/test/java/com/example/lab1/controller/TeamTaskLogControllerWebTest.java`

**文档骨架**

- 新建 `docs/lab4_dev_plan.md`
- 预留 `docs/lab4_test_cases.md`（原始测试用例表）
- 预留 `docs/lab4_ai_notes.md`（AI 使用记录原始素材）
- 更新 `docs/api.md`
- 更新 `docs/database.md`

#### `feature/lab4-integration` 负责内容

- 合并各功能分支；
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

- `service/impl/TaskOperationLogServiceImpl.java`（个人任务部分）
- `controller/PersonalTaskLogController.java`
- `service/impl/TaskServiceImpl.java`
- 如最终版做依赖日志，则修改 `service/impl/PersonalTaskDependencyServiceImpl.java`
- 对应测试文件

**阶段目标**

1. 第一版先完成：
   - 创建个人任务写日志
   - 修改个人任务状态写日志
   - `GET /api/tasks/{taskId}/logs`
2. 最终版补齐：
   - 修改基本信息日志
   - 删除任务日志
   - 个人任务依赖变更日志（可选）

### 8.4 成员 C：`feature/backend-team-task-log`

**职责**

- 团队任务日志查询与写入；
- 接入 `TeamTaskServiceImpl`；
- 如需要，扩展到 `TeamLifecycleServiceImpl` 处理成员离队导致负责人变化的日志；
- 团队任务日志测试。

**主要文件**

- `service/impl/TaskOperationLogServiceImpl.java`（团队任务部分）
- `controller/TeamTaskLogController.java`
- `service/impl/TeamTaskServiceImpl.java`
- 如做高级日志，再改：
  - `service/impl/TeamTaskDependencyServiceImpl.java`
  - `service/impl/TeamLifecycleServiceImpl.java`

**阶段目标**

1. 第一版先完成：
   - 创建团队任务写日志
   - 修改团队任务状态写日志
   - `GET /api/teams/{teamId}/tasks/{taskId}/logs`
2. 最终版补齐：
   - 修改基本信息日志
   - 修改负责人日志
   - 删除任务日志
   - 依赖变更 / 成员离队导致 unassign 日志（可选）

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

### 8.6 成员 E：`feature/lab4-quality`

**职责**

- 设计并维护测试用例表；
- 补自动化测试；
- 组织回归测试、截图材料、README 中的测试说明；
- 协助整理 AI 协作记录与实验报告素材。

**主要产出**

- `docs/lab4_test_cases.md`
- 至少 12 条测试用例
- 至少 4 条可验证截图
- 自动化测试补充：
  - 一个业务层单元测试
  - 一个日志接口测试
  - 一个无权限异常测试
  - 一个 Lab1~Lab3 回归测试

**建议把 12 条测试用例先按类别分桶**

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
- 成员 E：测试用例表先出第一版，自动化测试骨架同步搭建

### 第三阶段：第一版收口（2026-06-10 ~ 2026-06-12）

- 合并后端日志基础能力
- 合并前端日志展示基础能力
- 确认已完成至少 2 类日志
- 产出至少 6 条测试用例设计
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

### 10.1 自动化测试最低覆盖要求

至少完成以下 4 类自动化测试：

1. **业务层单元测试**  
   例如：任务状态变更后是否生成日志

2. **接口测试**  
   例如：`GET /api/tasks/{taskId}/logs` 或 `GET /api/teams/{teamId}/tasks/{taskId}/logs`

3. **无权限测试**  
   例如：非团队成员查看团队任务日志返回 403 / 404

4. **回归测试**  
   例如：个人任务 CRUD、团队成员权限、任务依赖 DONE 限制等旧能力仍正常

### 10.2 手工验收与截图建议

优先截以下 4 类图：

1. 创建任务后出现第一条日志
2. 修改状态后新增状态变更日志
3. 团队任务负责人变更日志
4. 无权限用户访问日志接口被拒绝

### 10.3 第一版测试用例表建议先写的 6 条

1. 创建个人任务生成日志
2. 修改个人任务状态生成日志
3. 创建团队任务生成日志
4. 修改团队任务状态生成日志
5. 非拥有者查看个人任务日志被拒绝
6. 非团队成员查看团队任务日志被拒绝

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
