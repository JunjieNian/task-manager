# Lab4 测试用例与截图计划（第 4 组）

> 本文档用于记录 Lab4 的手工验收测试用例、截图计划与执行口径。  
> 本组约定：**手工验收测试由组长在联调完成后统一执行**，执行方式以**浏览器开发者工具控制台 + Network 面板 + 页面结果**为主。

---

## 1. 执行口径

### 1.1 统一执行人

- 所有手工验收测试由**组长统一执行**；
- 各组员负责提供自己模块的接口说明、前置数据和异常复现方法；
- 最终截图、测试结果与实验报告中的“实际结果”由组长统一收口。

### 1.2 统一执行方式

- 对前端可直接操作的场景：先通过页面触发，再在浏览器控制台或 Network 面板辅助验证；
- 对权限、异常、边界等需要精确确认状态码的场景：优先在浏览器控制台用 `fetch` 发请求；
- 对接口返回需要留证的场景：保留请求 URL、状态码、响应体与页面表现。

### 1.3 截图统一要求

每条截图证据尽量至少包含以下 2 类信息：

1. 浏览器控制台中的请求代码、调用过程或返回结果；
2. Network 面板中的请求 URL、HTTP 状态码、响应体；
3. 页面上的成功提示、错误提示或日志展示区域；
4. 与测试用例编号对应的文件名或标注。

### 1.4 截图命名建议

- `TC-09-创建个人任务日志.png`
- `TC-10-个人任务状态变更日志.png`
- `TC-14-非团队成员访问日志被拒绝.png`

若一张图不足以证明完整过程，可拆成：

- `TC-12a-修改负责人请求.png`
- `TC-12b-负责人变更日志结果.png`

---

## 2. 测试范围分布

本次 Lab4 测试用例按以下范围覆盖：

- Lab1 回归：3 条
- Lab2 回归：2 条
- Lab3 回归：3 条
- Lab4 日志：4 条
- 权限异常：2 条

共计 **14 条候选测试用例**。

其中建议 `lab4-v1` 优先完成以下 6 条：

1. `TC-03`：个人任务 CRUD 回归
2. `TC-04`：团队角色权限回归
3. `TC-09`：创建个人任务生成日志
4. `TC-10`：修改个人任务状态生成日志
5. `TC-11`：创建团队任务生成日志
6. `TC-14`：非团队成员查看团队任务日志被拒绝

---

## 3. 测试用例表

> 建议报告中使用字段：`用例编号 / 测试目标 / 前置条件 / 操作步骤 / 预期结果 / 实际结果 / 证据截图编号`

| 用例编号 | 类别 | 测试目标 | 前置条件 | 操作步骤 | 预期结果 | 证据截图建议 |
|---|---|---|---|---|---|---|
| TC-01 | Lab1 回归 | 验证用户可正常注册 | 系统已启动，用户名未占用 | 在注册页面填写合法用户名和密码，或在控制台调用注册接口 | 返回成功，数据库新增用户 | 可不截图，或保留注册成功响应 |
| TC-02 | Lab1 回归 | 验证用户可正常登录并恢复登录态 | 已存在合法用户 | 登录后刷新页面，观察前端是否通过 `/api/auth/me` 恢复登录态 | 登录成功，刷新后仍识别当前用户 | 可截图控制台或 Network 中 `/api/auth/me` |
| TC-03 | Lab1 回归 | 验证个人任务 CRUD 未回退 | 用户已登录 | 创建个人任务 → 查看详情 → 修改任务 → 删除任务 | 四类操作均成功，旧接口行为保持正确 | 建议截图创建或修改成功结果 |
| TC-04 | Lab2 回归 | 验证团队 Owner/Admin/Member 权限仍正确 | 已存在团队和 3 种角色成员 | 分别用不同角色尝试创建或编辑团队任务 | 有权限角色成功，无权限角色被拒绝 | 建议保留一个成功、一个失败截图 |
| TC-05 | Lab2 回归 | 验证非团队成员访问团队任务被拦截 | 存在一个非成员用户 | 非成员在控制台请求 `/api/teams/{teamId}/tasks` | 返回无权限错误，不泄露任务数据 | 建议截图 Network 响应 |
| TC-06 | Lab3 回归 | 验证前置任务未完成时不能把任务设为 DONE | 已存在依赖关系 A 依赖 B，且 B 未完成 | 尝试将 A 状态改为 DONE | 返回依赖阻塞错误，任务状态不变 | 建议截图错误码与提示 |
| TC-07 | Lab3 回归 | 验证成员离开团队后任务被自动取消指派 | 某成员是团队任务负责人 | 该成员执行离队操作，再查看相关团队任务 | 相关任务 `assignee` 变为 `null`，原成员失去访问权限 | 建议截图离队前后任务对比 |
| TC-08 | Lab3 回归 | 验证团队解散后团队相关接口失效 | Owner 拥有一个团队 | Owner 解散团队，再访问团队详情或任务接口 | 返回团队不存在或无效访问错误 | 建议截图解散后错误响应 |
| TC-09 | Lab4 日志 | 验证创建个人任务会生成日志 | 用户已登录 | 创建个人任务，再请求 `/api/tasks/{taskId}/logs` | 返回至少 1 条创建日志，操作人为当前登录用户 | **必截图** |
| TC-10 | Lab4 日志 | 验证修改个人任务状态会生成日志 | 已存在个人任务 | 将状态从 TODO 改为 DONE，再请求日志接口 | 新增 1 条状态变更日志，含前后状态摘要 | **必截图** |
| TC-11 | Lab4 日志 | 验证创建团队任务会生成日志 | Admin 已登录，团队成员可读 | 创建团队任务，再 `GET /api/teams/{teamId}/tasks/{taskId}/logs` | 返回至少 1 条 `TASK_CREATED`，`summary` 为「创建了任务」，操作人为创建者 | **建议截图**（后端已实现，见 §8.1） |
| TC-12 | Lab4 日志 | 验证修改团队任务负责人会生成日志 | 已存在团队任务且存在新负责人 | 将负责人从 A 改为 B，再请求日志接口 | 新增负责人变更日志，说明原负责人和新负责人 | **建议截图**（final 已实现，见 §8.4） |
| TC-13 | 权限异常 | 验证非拥有者不能查看个人任务日志 | 用户 A 的任务已存在，用户 B 已登录 | 用户 B 在控制台调用 `/api/tasks/{taskId}/logs` | 返回无权限或资源不存在错误 | **建议截图** |
| TC-14 | 权限异常 | 验证非团队成员不能查看团队任务日志 | 已存在团队任务，且用户不属于该团队 | 在控制台调用 `/api/teams/{teamId}/tasks/{taskId}/logs` | HTTP 403，`code=60301`，`data` 为 null，不泄露日志 | **必截图**（后端已实现，见 §8.1 / §8.5） |

---

## 4. 推荐截图清单

为满足课程“至少 4 条测试用例提供截图证明”的要求，建议优先保留以下截图：

1. `TC-09`：创建个人任务后查询到首条日志
2. `TC-10`：个人任务状态变更日志
3. `TC-11` 或 `TC-12`：团队任务日志成功展示
4. `TC-13` 或 `TC-14`：无权限访问日志被拒绝

推荐保底方案（团队 v1 可用 TC-11 替代 TC-12）：

- `TC-09`
- `TC-10`
- `TC-11`（团队创建日志；TC-12 负责人变更留待最终版）
- `TC-14`

---

## 5. 浏览器控制台执行建议

### 5.1 适合在控制台直接执行的场景

- 查看个人任务日志
- 查看团队任务日志
- 非拥有者查看个人任务日志
- 非团队成员查看团队任务日志
- 团队解散后访问失效验证

### 5.2 适合“页面操作 + 控制台验证”的场景

- 创建个人任务后查看日志
- 修改个人任务状态后查看日志
- 创建团队任务后查看日志
- 修改团队任务负责人后查看日志

### 5.3 截图时建议保留的信息

- Console 中的 `fetch(...)` 请求或页面操作后的输出；
- Network 中的 Request URL；
- Response 状态码；
- Response Body 中的 `code`、`message`、`data`；
- 页面中的提示信息或日志列表。

---

## 6. 第一版与最终版测试安排

### 6.1 `lab4-v1` 前必须完成

- 先整理并确认 6 条首版测试用例：
  - `TC-03`
  - `TC-04`
  - `TC-09`
  - `TC-10`
  - `TC-11`
  - `TC-14`
- 至少准备 2 条可截图证据；
- 与第一版已完成的日志功能保持一致。

### 6.2 `lab4-final` 前必须完成

- 用例表不少于 12 条，建议保留本文 14 条；
- 至少 4 条测试用例有截图或接口结果证据；
- 自动化测试覆盖：
  - 一个业务层单元测试
  - 一个日志接口测试
  - 一个无权限异常测试
  - 一个 Lab1~Lab3 回归测试
- 测试用例表、截图证据、自动化测试结果、实验报告中的“实际结果”保持一致。

---

## 7. 最终通过口径

最终版提交前，组长需确认以下事项全部成立：

1. 所有测试用例编号统一；
2. 手工验收均由组长在联调后统一执行；
3. 至少 4 条截图已留档；
4. 截图与测试用例编号一一对应；
5. 报告中的“实际结果”与本文件一致；
6. 若某条测试未通过，已在报告中明确说明原因、影响范围与后续处理。

---

## 8. 自动化测试映射（`feature/backend-team-task-log`）

> 以下由成员 C 在 `feature/backend-team-task-log` 落地（v1 + final），与 `docs/lab4_dev_plan.md` §8.4 一致。手工验收仍由组长执行；自动化用于 MR / CI / 华为云静态检查回归。

### 8.1 与验收用例对应关系

| 手工用例 | 自动化覆盖（代表类 / 方法） |
|---|---|
| TC-11 创建团队任务生成日志 | `Lab4TeamTaskLogV1IntegrationTest.tc11_createTaskThenQueryLogsViaHttp`；`TeamTaskCreateLogIntegrationTest.createTask_persistsCreationLogReadableByMember` |
| TC-11 状态变更日志（联调时可一并验证） | `Lab4TeamTaskLogV1IntegrationTest.patchStatusThenQueryLogsViaHttp`；`TeamTaskCreateLogIntegrationTest.patchStatus_appendsStatusChangeLog` |
| TC-12 修改负责人生成日志 | `Lab4TeamTaskAssigneeLogIntegrationTest.tc12_reassignViaPut_memberQueriesAssigneeChangedLog`；`TeamTaskCreateLogIntegrationTest.updateTask_reassignAssignee_appendsAssigneeChangedLog`；`TeamTaskServiceImplTest.AssigneeChangeOperationLog` / `AssigneeChangeErrorsAndBoundary` |
| TC-14 非成员查团队任务日志 | `Lab4TeamTaskLogV1UnauthorizedAccessTest.tc14_outsiderCannotQueryTeamTaskLogs`；`TeamTaskLogControllerWebTest.listTeamLogs_notMemberReturnsForbidden` |

### 8.2 测试分层

| 分层 | 类 | 说明 |
|---|---|---|
| Service 单元 | `TaskOperationLogServiceImplTest`、`TeamTaskServiceImplTest` | Mock 仓储与权限，断言写/读逻辑 |
| 接口（Web） | `TeamTaskLogControllerWebTest` | Mock Service，验证 HTTP 状态码与 JSON |
| Service 集成 | `TeamTaskCreateLogIntegrationTest`、`TeamTaskLogQueryIntegrationTest`、`Lab4TeamTaskBasicInfoLogIntegrationTest`、`Lab4TeamTaskAssigneeLogIntegrationTest`、`Lab4TeamTaskDeleteLogIntegrationTest`、`Lab4TeamTaskDependencyAndLeaveLogIntegrationTest`、`Lab4TeamTaskLogFinalIntegrationTest` | H2 + 真实 Service |
| Controller 集成 | `TeamTaskLogControllerIntegrationTest`（含 `FinalLogTypesViaHttp`） | H2 + MockMvc GET 全链路 |
| v1 端到端 | `Lab4TeamTaskLogV1IntegrationTest` | POST 创建 → PATCH 状态 → GET 查询 |
| final 端到端 | `Lab4TeamTaskLogFinalIntegrationTest` | 全 action 串联 + 删后查询 + 离队 unassign |
| 越权 | `Lab4TeamTaskLogV1UnauthorizedAccessTest`、`Lab4TeamTaskLogFinalUnauthorizedAccessTest` | 读 / 写路径拒绝 |
| 冒烟 | `Lab4TeamTaskLogV1SmokeTest` | 单测串联 v1 能力 + 越权拒绝 |

### 8.3 运行命令

```bash
# 成员 C v1 冒烟（快速验收）
cd backend && mvn -Dtest=Lab4TeamTaskLogV1SmokeTest test

# 成员 C final 相关子集
cd backend && mvn -Dtest=Lab4TeamTaskLogFinal*,TeamTaskLogController*,TeamLifecycleServiceImplTest,TeamTaskDependencyServiceImplTest test

# 成员 C 相关测试全集（v1 + final）
cd backend && mvn -Dtest=Lab4TeamTaskLog*,TeamTaskLog*,TeamTaskCreateLog*,TeamLifecycleServiceImplTest,TeamTaskDependencyServiceImplTest test

# 全量回归
cd backend && mvn test
```

### 8.4 final 增量（负责人变更，已实现）

| 手工用例 | 自动化覆盖 |
|---|---|
| TC-12 修改负责人 | `Lab4TeamTaskAssigneeLogIntegrationTest`（HTTP PUT + GET、越权 403/60403、取消指派、组合变更） |
| TC-12 异常与边界 | `TeamTaskServiceImplTest.AssigneeChangeErrorsAndBoundary`；`TeamTaskCreateLogIntegrationTest.AssigneeChangeLogBoundary` |
| TC-12 红灯（可选） | `TeamTaskServiceImplTest.AssigneeChangeRedLight`；`TeamTaskServiceImplRobustnessRedLightTest.AssigneeChangeOperationLog`（`@Disabled`） |

**Lab4-final 团队任务日志已全部接入**（依赖 / 离队 unassign 见 `Lab4TeamTaskDependencyAndLeaveLogIntegrationTest`）

| 手工场景 | 自动化覆盖 |
|---|---|
| 删除团队任务写日志 | `Lab4TeamTaskDeleteLogIntegrationTest`；`TeamTaskServiceImplTest.DeleteTaskOperationLog` |
| TC-07 成员离队 unassign | `Lab4TeamTaskDependencyAndLeaveLogIntegrationTest.memberLeave_unassignsTaskAndWritesUnassignedLog` |
| 依赖增删日志 | `TeamTaskDependencyServiceImplTest.DependencyOperationLog`；`Lab4TeamTaskDependencyAndLeaveLogIntegrationTest` |

### 8.5 final 全场景测试矩阵（§8.4 最终版）

| 场景 / action | 单元 | Service 集成 | Controller 集成 | Web 接口 | 越权 | 红灯 |
|---|---|---|---|---|---|---|
| `TASK_CREATED` | `TeamTaskServiceImplTest` | `TeamTaskCreateLogIntegrationTest` | `TeamTaskLogControllerIntegrationTest` | `TeamTaskLogControllerWebTest` | `Lab4TeamTaskLogV1UnauthorizedAccessTest` | — |
| `TASK_STATUS_CHANGED` | `TeamTaskServiceImplTest` | `TeamTaskCreateLogIntegrationTest` | 同上 | 同上 | — | `TeamTaskServiceImplTest` |
| `TASK_UPDATED` | `TeamTaskServiceImplTest.BasicInfoOperationLog` | `Lab4TeamTaskBasicInfoLogIntegrationTest` | `FinalLogTypesViaHttp` | `FinalLogActionSerialization` | `Lab4TeamTaskLogFinalUnauthorizedAccessTest` | — |
| `TASK_ASSIGNEE_CHANGED` | `AssigneeChangeOperationLog` | `Lab4TeamTaskAssigneeLogIntegrationTest` | `FinalLogTypesViaHttp` | `FinalLogActionSerialization` | final 越权 + `60403` | `AssigneeChangeRedLight` |
| `TASK_DELETED` | `DeleteTaskOperationLog` | `Lab4TeamTaskDeleteLogIntegrationTest` | `member_cannotReadLogsAfterTaskDeleted` | `FinalLogActionSerialization` | member DELETE 拒绝 | — |
| `TASK_DEPENDENCY_*` | `DependencyOperationLog` | `Lab4TeamTaskDependencyAndLeaveLogIntegrationTest` | `Lab4TeamTaskLogFinalIntegrationTest` | `FinalLogActionSerialization` | member 加依赖拒绝 | `TeamTaskDependencyServiceImplTest.RedLight` |
| `TASK_UNASSIGNED_BY_MEMBER_LEAVE` | `TeamLifecycleServiceImplTest` | `Lab4TeamTaskLogFinalIntegrationTest` / TC-07 | — | `FinalLogActionSerialization` | — | `leaveTeam_logWriteFails` |
| 全 action 串联 | — | `Lab4TeamTaskLogFinalIntegrationTest.AllLogTypes` | — | — | `outsiderCannotReadLogs` | 依赖 / Lifecycle 红灯 |

### 8.6 成员 C 收口状态（2026-06-14）

| 项目 | 结论 |
|---|---|
| 功能 | §8.4 v1 + final 全部 action 已实现 |
| 自动化 | 单元 / 集成 / 接口 / 越权 / 红灯（`@Disabled`）已覆盖 |
| 回归 | 全量 `mvn test`：518 通过，0 失败 |
| 远端检查 | 华为云 CodeCheck 静态检查通过 |
| 分支 | `feature/backend-team-task-log` 开发阶段结束，待合并联调 |

---

## 9. 成员 E 质量补充（`feature/lab4-quality`）

> 本节用于记录成员 E 在质量收口分支补充的自动化门禁、截图取证清单与运行结果。

### 9.1 自动化测试补充映射

| 质量要求 | 自动化覆盖 | 说明 |
|---|---|---|
| 一个业务层单元测试 | `TaskServiceImplTest.createTask_recordsCreationLog` | Mock Service 层，断言创建个人任务会调用 `recordPersonalTaskAction` 写入 `TASK_CREATED` |
| 一个业务层单元测试 | `TaskServiceImplTest.statusChanged_recordsOperationLog` | Mock Service 层，断言个人任务状态变化会写入 `TASK_STATUS_CHANGED` 与前后状态 JSON |
| 一个日志接口测试 | `Lab4QualityCoverageIntegrationTest.tc09_createPersonalTaskThenQueryCreationLog` | H2 + 真实 Service + MockMvc，覆盖 `GET /api/tasks/{taskId}/logs` |
| 一个无权限异常测试 | `Lab4QualityCoverageIntegrationTest.tc13_outsiderCannotQueryPersonalTaskLogs` | 非拥有者读取个人任务日志返回 404，`data=null`，避免泄露私有日志 |
| 一个 Lab1~Lab3 回归测试 | `Lab4QualityCoverageIntegrationTest.lab1ToLab3Regression_personalCrudAndDependencyGate` | 覆盖个人任务创建 / 更新 / 删除、依赖 DONE 门禁与依赖删除清理 |

### 9.2 成员 E 推荐运行命令

```bash
cd backend
mvn -Dtest=TaskServiceImplTest,Lab4QualityCoverageIntegrationTest test
```

### 9.3 本次运行结果

| 日期 | 命令 | 结果 |
|---|---|---|
| 2026-06-09 | `mvn -Dtest=TaskServiceImplTest,Lab4QualityCoverageIntegrationTest test` | 通过：`Tests run: 15, Failures: 0, Errors: 0, Skipped: 0` |

### 9.4 截图取证清单（至少 4 条）

| 截图编号 | 对应用例 | 建议文件名 | 必须包含的可验证信息 |
|---|---|---|---|
| SC-01 | TC-09 | `SC-01-TC-09-创建个人任务日志.png` | `/api/tasks/{taskId}/logs` 返回 `TASK_CREATED`、当前操作人、任务标题快照 |
| SC-02 | TC-10 | `SC-02-TC-10-个人任务状态变更日志.png` | 状态从 `TODO` 到 `DONE` 或 `IN_PROGRESS` 的日志摘要与 `detailJson` |
| SC-03 | TC-11 | `SC-03-TC-11-创建团队任务日志.png` | `/api/teams/{teamId}/tasks/{taskId}/logs` 返回 `TASK_CREATED`，团队成员可读 |
| SC-04 | TC-14 | `SC-04-TC-14-非成员读取团队日志被拒绝.png` | HTTP 403、`code=60301`、`data=null`，无日志内容泄露 |

截图建议由组长在联调环境统一截取；成员 E 负责确保截图编号、测试用例编号、自动化覆盖与实验报告引用保持一致。
