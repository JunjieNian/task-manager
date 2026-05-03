# Lab2 开发方案（第 4 组）

> 截止日期：**2026-05-05（周二）23:59**
> 基础前提：在 Lab1（`com.example.lab1`）现有前后端基础上增量扩展
> 包名约定：保留 `com.example.lab1`，不做大规模重命名

---

## 1. 评分结构与核心目标

在 Lab1 "注册登录 + 个人任务管理" 基础上，扩展 **团队协作 + 角色权限 + 团队任务**。

| 类别 | 分值 | 关键项 |
|---|---|---|
| 功能实现 | 50 | 团队创建与成员管理（12）、角色与权限控制（20）、我的团队（4）、个人任务列表扩展（3）、数据隔离（6）、前端交互（5） |
| 技术与工程质量 | 40 | Git 协作（5）、代码整洁 + Javadoc（10）、CodeArts 质量门禁（5）、防御性编程（10）、单元测试（10） |
| AI 协作与设计说明 | 10 | AI 使用记录（5）、关键设计决策说明（5） |

---

## 2. 初始化完成清单

> 以下内容已在 `feature/lab2-init` 分支由组长完成。所有人从此分支拉新分支即可并行开发。

### 2.1 数据库（`backend/src/main/resources/schema.sql`）

- [x] `teams` 表：id / name / created_at / updated_at
- [x] `team_members` 表：id / team_id / user_id / role / joined_at + **UNIQUE(team_id, user_id)**
- [x] `team_tasks` 表：id / team_id / creator_id / assignee_id / title / description / status / priority / due_at / created_at / updated_at

### 2.2 后端骨架（`backend/src/main/java/com/example/lab1/`）

| 层 | 已创建文件 | 当前状态 |
|---|---|---|
| Entity | `entity/Team.java` `entity/TeamMember.java` `entity/TeamTask.java` `entity/TeamRole.java` | JPA 注解完整，可直接建表 |
| Repository | `repository/TeamRepository.java` `repository/TeamMemberRepository.java` `repository/TeamTaskRepository.java` | 基础查询方法已声明 |
| DTO | `dto/TeamCreateRequest.java` `dto/AddTeamMemberRequest.java` `dto/UpdateTeamMemberRoleRequest.java` `dto/TeamTaskRequest.java` `dto/UpdateTeamTaskStatusRequest.java` `dto/TeamVO.java` `dto/TeamMemberVO.java` `dto/TeamTaskVO.java` `dto/MyTaskItemVO.java` | `@NotBlank` / `@NotNull` / `@Size` 校验注解已加 |
| Service 接口 | `service/TeamService.java` `service/TeamTaskService.java` `service/MyTaskQueryService.java` `service/TeamPermissionService.java` | Javadoc 已写，方法签名已定 |
| Service Impl | `service/impl/TeamServiceImpl.java` `service/impl/TeamTaskServiceImpl.java` `service/impl/MyTaskQueryServiceImpl.java` `service/impl/TeamPermissionServiceImpl.java` | 全部 `throw UnsupportedOperationException("TODO: Lab2")` |
| Controller | `controller/TeamController.java` `controller/TeamTaskController.java` `controller/MyTaskController.java` | 路由注解与 `@Valid` 已挂，方法体待实现 |
| ErrorCode | `common/ErrorCode.java` 新增 60xxx 段 | `NOT_TEAM_MEMBER(60301)` `REQUIRE_ADMIN(60302)` `REQUIRE_OWNER(60303)` `NOT_TASK_ASSIGNEE(60304)` `ALREADY_MEMBER(60901)` `TEAM_NOT_FOUND(60401)` `TEAM_TASK_NOT_FOUND(60402)` `ASSIGNEE_NOT_TEAM_MEMBER(60403)` |
| Test | `test/.../service/TeamServiceImplTest.java` `test/.../controller/TeamControllerWebTest.java` | 空壳，含测试用例注释提示 |

### 2.3 前端骨架

| 层 | 已创建文件 |
|---|---|
| API | `src/api/team.js` `src/api/teamTask.js` `src/api/myTask.js`（接口路径已对齐后端） |
| Store | `src/stores/team.js` `src/stores/myTask.js`（state 结构已定义，action 待实现） |
| View | `src/views/MyTeamsView.vue` `src/views/TeamSpaceView.vue` `src/views/MyTaskView.vue`（占位） |
| Router | `src/router/index.js` 已挂：`/teams` → MyTeamsView、`/teams/:id` → TeamSpaceView、`/my-tasks` → MyTaskView |

---

## 3. 关键设计决策

> 答辩和报告需要解释这些决策的 why，建议每位成员熟读。

### 3.1 个人任务与团队任务完全隔离

保留 Lab1 `tasks` 表作个人任务，新增 `team_tasks` 作团队任务，不合并。
**原因**：兼容 Lab1 现有接口；两者业务语义不同，隔离可防止越权逻辑复杂化；便于后续 Lab 独立扩展。

### 3.2 Owner 身份不另存

不在 `teams` 表加 `owner_id`，通过 `team_members.role = OWNER` 判定。避免两份数据源不同步。

### 3.3 权限校验集中在 TeamPermissionService

不在 Controller 散落权限判断，而是统一四个方法：

| 方法 | 校验内容 | 失败错误码 |
|---|---|---|
| `requireMembership(teamId, userId)` | 是否团队成员 | `NOT_TEAM_MEMBER (60301)` |
| `requireAdmin(teamId, userId)` | 是否 Admin 或 Owner | `REQUIRE_ADMIN (60302)` |
| `requireOwner(teamId, userId)` | 是否 Owner | `REQUIRE_OWNER (60303)` |
| `requireTaskAssignee(teamId, taskId, userId)` | 任务是否分配给自己 | `NOT_TASK_ASSIGNEE (60304)` |

### 3.4 Member 改状态与 Admin 完整更新拆成两个接口

- `PUT  .../tasks/{taskId}` — Admin/Owner 完整更新（标题/描述/优先级/负责人/状态）
- `PATCH .../tasks/{taskId}/status` — Member 只改自己负责任务的状态

不走同一个入口，角色边界最清楚，代码和测试都更简单。

---

## 4. API 契约（全员参考）

### Lab1 保留接口（无需改动）

```
GET    /api/tasks          个人任务分页列表
GET    /api/tasks/{id}     个人任务详情
POST   /api/tasks          创建个人任务
PUT    /api/tasks/{id}     更新个人任务
DELETE /api/tasks/{id}     删除个人任务
```

### Lab2 新增接口

```
GET    /api/teams                                    [登录用户]    当前用户团队列表
POST   /api/teams                                    [登录用户]    创建团队
GET    /api/teams/{teamId}                           [团队成员]    团队详情

GET    /api/teams/{teamId}/members                   [团队成员]    成员列表
POST   /api/teams/{teamId}/members                   [Owner]       添加成员
PUT    /api/teams/{teamId}/members/{userId}/role      [Owner]       修改成员角色

GET    /api/teams/{teamId}/tasks                     [团队成员]    团队任务列表
GET    /api/teams/{teamId}/tasks/{taskId}            [团队成员]    团队任务详情
POST   /api/teams/{teamId}/tasks                     [Admin/Owner] 创建团队任务
PUT    /api/teams/{teamId}/tasks/{taskId}            [Admin/Owner] 完整更新团队任务
PATCH  /api/teams/{teamId}/tasks/{taskId}/status     [Assignee]    仅改任务状态
DELETE /api/teams/{teamId}/tasks/{taskId}            [Admin/Owner] 删除团队任务

GET    /api/my-tasks                                 [登录用户]    跨团队聚合"我的任务"
```

---

## 5. 分支分工与待填充代码

### 5.1 成员与分支总览

| 成员 | 分支 | 内容概述 | 依赖 |
|---|---|---|---|
| **组长**（组长） | `feature/lab2-init` + `feature/lab2-integration` | 骨架初始化（**已完成**）；`/api/my-tasks` 实现；最终联调 + 质量门禁 + 单测 + 报告 | 无 / 其他四个分支 merge 后 |
| **成员 B** | `feature/backend-team-membership` | 后端团队 CRUD + 成员管理 + 权限校验 Service | lab2-init |
| **成员 C** | `feature/backend-team-task` | 后端团队任务 CRUD + 成员仅改状态 | lab2-init |
| **成员 D** | `feature/frontend-teams` | 前端导航 + "我的团队"页 + 扩展后的"个人任务列表"页 | lab2-init |
| **成员 E** | `feature/frontend-team-space` | 前端"团队空间"页：任务列表/详情/编辑 + 成员列表 + 角色管理交互 | lab2-init |

> 每人 **至少 5 次 commit**，自然拆分为：实现核心逻辑 → 补全边界处理 → 补测试/修 review。

---

### 5.2 组长：`feature/lab2-init` + `feature/lab2-integration`

**职责**：骨架初始化（已完成）+ `/api/my-tasks` 实现 + 最终联调收口

#### 已完成（lab2-init）

schema.sql 三张新表、全部 Entity/Repository/DTO/Service 接口及 Impl 骨架、Controller 骨架、ErrorCode 预留、前端 API/Store/View/Router 占位、空测试文件。

#### 需要实现的代码（lab2-integration 或独立分支）

```
backend/src/main/java/com/example/lab1/
├── service/impl/MyTaskQueryServiceImpl.java  ← 实现 listMyTasks：查 findByAssigneeId + 批量填充 teamName
└── controller/MyTaskController.java          ← 把 throw 替换为 currentUserIdProvider + myTaskQueryService 调用
```

#### 需要关注的 DTO

- `MyTaskItemVO`（teamName 需从 TeamRepository 查补；如需显示更多字段可扩展）

#### 联调阶段待处理

| 事项 | 具体内容 |
|---|---|
| 前后端联调 | 字段名对齐、接口返回格式调整 |
| 异常处理 | 确认 `GlobalExceptionHandler` 正确映射 Lab2 ErrorCode → HTTP 状态码（400/403/404/409） |
| SecurityConfig | 确认 `/api/teams/**` 和 `/api/my-tasks` 路径在认证范围内（当前 `anyRequest().authenticated()` 已覆盖） |
| CodeArts 质量门禁 | 致命 = 0，严重 = 0 |
| Javadoc | 确保 TeamService + TeamTaskService 的 public 方法有完整 Javadoc（初始化已写） |
| 单测补齐 | `TeamServiceImplTest` + `TeamControllerWebTest` 各至少覆盖正常/异常/权限用例 |
| README | 更新项目启动方式、Lab2 功能说明 |
| 报告截图 | 合并请求截图 / 每人最近 5 条 Commit / 质量门禁通过 / 防御性编程代码 / 单测代码 |

#### 建议 commit 拆分

1. `feat(my-tasks): implement MyTaskQueryServiceImpl`
2. `feat(my-tasks): wire MyTaskController to service`
3. `fix: adjust GlobalExceptionHandler for Lab2 error codes`
4. `test: add TeamServiceImplTest + TeamControllerWebTest`
5. `docs: update README for Lab2`

---

### 5.3 成员 B：`feature/backend-team-membership`

**职责**：团队创建、成员增删、角色变更、权限校验基础设施

#### 需要填充业务逻辑的文件

```
backend/src/main/java/com/example/lab1/
├── service/impl/TeamPermissionServiceImpl.java   ← 实现 4 个 require 方法（这是全组权限校验的基石）
├── service/impl/TeamServiceImpl.java             ← 实现 6 个方法（listTeams / createTeam / getTeam / listMembers / addMember / updateMemberRole）
├── controller/TeamController.java                ← 把 throw 替换为 currentUserIdProvider + teamService 调用
└── repository/TeamMemberRepository.java          ← 如需补查询方法（如 existsByTeamIdAndUserId）
```

#### 需要关注的 DTO（按需补字段）

- `TeamCreateRequest` / `AddTeamMemberRequest` / `UpdateTeamMemberRoleRequest`
- `TeamVO`（如需返回 currentUserRole 给前端做按钮隐显）
- `TeamMemberVO`（username 需从 `UserRepository` 查补）

#### 实现要点

1. `createTeam`：保存 Team 后，在 `team_members` 插入一条 `(teamId, userId, OWNER)` 记录
2. `addMember`：先 `requireOwner`，再检查 `findByTeamIdAndUserId` 防重复，重复则抛 `ALREADY_MEMBER(60901)`
3. `updateMemberRole`：先 `requireOwner`，不能对自己改角色，不能把别人设为 OWNER
4. `listMembers`：先 `requireMembership`，username 需额外查 `UserRepository`
5. **TeamPermissionServiceImpl 是成员 C（团队任务）和组长（my-tasks）都会调用的公共依赖，请优先完成**

#### 建议 commit 拆分

1. `feat: implement TeamPermissionServiceImpl (4 require methods)`
2. `feat: implement createTeam + listTeams in TeamServiceImpl`
3. `feat: implement addMember + updateMemberRole + listMembers`
4. `feat: wire TeamController to TeamService`
5. `test: add TeamServiceImplTest unit tests`

---

### 5.4 成员 C：`feature/backend-team-task`

**职责**：团队任务 CRUD + Member 仅改状态 + 团队任务列表接口

#### 需要填充业务逻辑的文件

```
backend/src/main/java/com/example/lab1/
├── service/impl/TeamTaskServiceImpl.java   ← 实现 6 个方法（listTasks / getTask / createTask / updateTask / patchStatus / deleteTask）
├── controller/TeamTaskController.java      ← 把 throw 替换为 currentUserIdProvider + teamTaskService 调用
└── repository/TeamTaskRepository.java      ← 如需补查询方法
```

> 注意：`MyTaskQueryServiceImpl` 和 `MyTaskController` 由组长负责，本分支不需要实现。

#### 需要关注的 DTO（按需补字段）

- `TeamTaskRequest` / `UpdateTeamTaskStatusRequest`
- `TeamTaskVO`（如需返回 assigneeName / creatorName 给前端展示）

#### 实现要点

1. `createTask`：先 `requireAdmin`，`creatorId = currentUserId`；如指定 assigneeId 需校验该用户是否为团队成员
2. `updateTask`：先 `requireAdmin`，全字段覆盖
3. `patchStatus`：先 `requireMembership`，再 `requireTaskAssignee`（确保任务分配给自己），**只改 status 字段**
4. `deleteTask`：先 `requireAdmin`
5. 依赖成员 B的 `TeamPermissionService` 实现；如成员 B尚未完成，可先 mock 或写好调用逻辑等合并后联调

#### 建议 commit 拆分

1. `feat: implement listTasks + getTask in TeamTaskServiceImpl`
2. `feat: implement createTask + updateTask`
3. `feat: implement patchStatus + deleteTask`
4. `feat: wire TeamTaskController to TeamTaskService`
5. `test: add TeamTaskServiceImpl or TeamTaskController unit tests`

---

### 5.5 成员 D：`feature/frontend-teams`

**职责**：前端导航 + "我的团队"页（`/teams`）+ 扩展后的"个人任务列表"页（`/my-tasks`）

#### 需要填充的文件

```
frontend/src/
├── stores/team.js          ← 实现团队列表级 action：fetchTeams / createTeam
├── stores/myTask.js        ← 实现 fetchMyTasks（调用 api/myTask.js）
├── views/MyTeamsView.vue   ← 我的团队列表 + 创建团队入口 + 角色标签
├── views/MyTaskView.vue    ← 个人任务 + 被分配的团队任务聚合展示
├── api/team.js             ← 已对齐后端，通常不需改；如需新增参数可直接改
├── api/myTask.js           ← 同上
└── router/index.js         ← 路由已挂好；如需调整登录后默认跳转或增加导航栏入口可改
```

#### 页面实现要点

**MyTeamsView.vue（/teams）**
- 展示当前用户所在的所有团队
- 每条显示角色标签（Owner / Admin / Member）
- 提供"创建团队"按钮和表单
- 点击团队跳转 `/teams/:id`

**MyTaskView.vue（/my-tasks）**
- 调用 `/api/my-tasks` 展示被分配给自己的所有团队任务
- 同时展示 `/api/tasks` 返回的个人任务（Lab1 原有）
- 每条团队任务显示来源团队名（teamName）
- 两种任务可用 Tab 或分区区分

#### 与成员 E的协作约定

`stores/team.js` 两人都会用到。建议分区维护：
- **成员 D**管 state 中的 `teams`（团队列表）+ action `fetchTeams` / `createTeam`
- **成员 E**管 state 中的 `currentTeam` / `members`（团队详情）+ 相关 action

如有冲突在 `feature/lab2-integration` 阶段由组长合并解决。

#### 建议 commit 拆分

1. `feat: implement team store fetchTeams + createTeam actions`
2. `feat: implement MyTeamsView (team list + create team form)`
3. `feat: implement myTask store + MyTaskView (aggregated task list)`
4. `feat: add navigation links (teams / my-tasks) to app layout`
5. `fix: polish UI and handle loading / empty states`

---

### 5.6 成员 E：`feature/frontend-team-space`

**职责**：前端"团队空间"页（`/teams/:id`）：团队任务列表/详情/编辑、成员列表、角色管理交互

#### 需要填充的文件

```
frontend/src/
├── stores/team.js             ← 实现团队详情级 action：fetchTeamDetail / fetchMembers / addMember / updateMemberRole
├── views/TeamSpaceView.vue    ← 团队空间主页面（成员区 + 任务区）
├── api/team.js                ← 已对齐后端，通常不需改
├── api/teamTask.js            ← 已对齐后端（含 patchStatus），通常不需改
└── (可选) 新建组件文件          ← 如 TeamTaskEditDialog.vue / MemberRoleDialog.vue
```

#### 页面实现要点

**TeamSpaceView.vue（/teams/:id）**

**成员区域**：
- 展示团队成员列表 + 角色标签
- Owner 可见"添加成员"按钮 → 输入用户名/ID 添加
- Owner 可见"修改角色"按钮 → 下拉选 Admin/Member

**任务区域**：
- 任务列表展示：标题 / 状态 / 优先级 / 负责人 / 截止时间
- Admin/Owner 可见"创建任务"、"编辑"、"删除"按钮
- Member 只能看到自己负责任务的"修改状态"按钮（调用 `PATCH .../status`）
- 任务创建/编辑用弹窗或侧栏表单

**权限控制**：前端只做按钮隐显，**真正权限由后端校验**。可根据后端返回的 `currentUserRole`（如果 TeamVO 补了此字段）来决定显隐。

#### 与成员 D的协作约定

`stores/team.js` 的分区维护方式见 §5.5。成员 E负责 `currentTeam` / `members` 相关 state 和 action。

#### 建议 commit 拆分

1. `feat: implement team store fetchTeamDetail + fetchMembers + addMember + updateMemberRole`
2. `feat: implement TeamSpaceView member list and role management`
3. `feat: implement TeamSpaceView task list with CRUD`
4. `feat: implement task create/edit dialog with form validation`
5. `fix: handle permission-based button visibility and edge cases`

---

## 6. 角色权限速查表

| 操作 | Member | Admin | Owner |
|---|:---:|:---:|:---:|
| 浏览团队任务列表 | ✅ | ✅ | ✅ |
| 修改自己负责的任务状态 | ✅ | ✅ | ✅ |
| 创建团队任务 | ❌ | ✅ | ✅ |
| 完整修改团队任务 | ❌ | ✅ | ✅ |
| 删除团队任务 | ❌ | ✅ | ✅ |
| 为任务分配负责人 | ❌ | ✅ | ✅ |
| 添加团队成员 | ❌ | ❌ | ✅ |
| 修改成员角色 | ❌ | ❌ | ✅ |

---

## 7. 质量要求 Checklist

### 防御性编程（10 分）

- [ ] DTO 请求参数全部加 `@NotBlank` / `@NotNull` / `@Size` 校验注解（**初始化已完成**）
- [ ] Service 返回集合用空列表，非集合用 Optional，不返回 null
- [ ] 后端对所有前端数据做有效性校验，不信任前端
- [ ] 异常"早抛出，晚捕获"；GlobalExceptionHandler 统一包装
- [ ] 错误响应包含 errorCode + message + 合理 HTTP 状态码（400/403/404/409/500）
- [ ] 内部异常堆栈不暴露给前端，日志中完整记录

### 单元测试（10 分）

- [ ] 至少 1 个 Service 方法的单元测试（`TeamServiceImplTest`）
- [ ] 至少 1 个 Controller 端点的单元测试（`TeamControllerWebTest`）
- [ ] 覆盖正常输入 + 异常输入 + 权限不足
- [ ] 使用 Mockito Mock 隔离依赖
- [ ] 使用 assert 断言

### 代码整洁（10 分）

- [ ] 至少两个类 public 方法有 Javadoc（TeamService + TeamTaskService **初始化已完成**）
- [ ] 命名清晰，用 `TeamRole` 枚举替代硬编码字符串
- [ ] 行宽 ≤ 120，合理空行缩进
- [ ] 一个方法一件事，卫语句减少嵌套

### Git 协作（5 分）

- [ ] 每人至少 5 次 commit
- [ ] 分支命名规范（`feature/xxx`）
- [ ] 至少 1 次合并请求（截图需体现源分支 / 目标分支 / 包含的 Commit）

### CodeArts 质量门禁（5 分）

- [ ] 致命问题数 = 0
- [ ] 严重问题数 = 0

### 实验报告必需截图

- [ ] 1 张合并请求截图（源分支 + 目标分支 + Commit 列表）
- [ ] 每人最近 5 条 Commit 截图
- [ ] 2 张 Javadoc 代码截图
- [ ] 1 张质量门禁通过截图
- [ ] 1 张后端参数校验代码截图
- [ ] 1 张异常包装代码截图
- [ ] 几张错误 API 调用的响应截图（含 HTTP 状态码 + 错误信息）
- [ ] 1 张 Service 层单测代码截图
- [ ] 1 张 Controller 层单测代码截图
