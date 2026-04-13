# Lab2 开发方案与空模块初始化说明

> 适用对象：第 4 组 Lab2 增量开发  
> 适用前提：在 Lab1 现有前后端基础上继续扩展，不推倒重来  
> 文档用途：放入 `docs/` 目录，作为本组 Lab2 的设计说明、开发路线与初始化依据

---

## 1. 本次 Lab2 的核心目标

Lab2 不是重新做一个新系统，而是在 Lab1 “注册登录 + 个人任务管理”的基础上，继续扩展出“团队协作 + 角色权限 + 团队任务”的能力。

因此，本次开发要坚持两个原则：

1. **增量开发**：尽量复用 Lab1 已有的目录结构、认证机制、异常处理、测试方式和前端技术栈。
2. **强约束设计**：前端可以隐藏按钮，但真正的权限边界必须由后端负责校验。

从评分点看，Lab2 不仅看功能是否能跑，还非常重视：
- 跨团队数据隔离
- 权限控制是否严谨
- Git 协作过程
- CodeArts 质量门禁
- 防御性编程
- 单元测试
- 关键设计决策是否解释得清楚

---

## 2. 基于 Lab1 现有结构的总体策略

### 2.1 不重构项目骨架，只做增量扩展

你们 Lab1 已经具备较清晰的工程结构：

- 后端：`controller / service / service/impl / repository / entity / dto / exception / security`
- 前端：`api / stores / views / router / utils / constants`

因此，Lab2 建议继续沿用当前分层，不额外拆多模块，不切换技术栈，不做大规模目录重命名。

### 2.2 不建议在本轮把包名从 `lab1` 改成 `lab2`

当前后端包名是 `com.example.lab1`。从“命名语义”看确实像 Lab1，但如果本轮为了“整洁”大规模重命名：

- 会引入大量无业务价值的改动；
- 容易打乱 Git 历史；
- 会增加前后端联调前的额外风险。

因此本轮更建议：

- **保留现有包名和工程名**；
- 在文档与 README 中说明“Lab2 基于 Lab1 增量扩展”；
- 把精力集中在团队功能和权限边界上。

---

## 3. 建议采用的数据建模方案

### 3.1 建模目标

本次新增的核心对象有三个：

1. 团队（Team）
2. 团队成员关系（TeamMember）
3. 团队任务（TeamTask）

### 3.2 建议表结构

#### 1）teams

```sql
CREATE TABLE teams (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    name VARCHAR(100) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
);
```

#### 2）team_members

```sql
CREATE TABLE team_members (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    team_id BIGINT NOT NULL,
    user_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    joined_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT fk_team_members_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_team_members_user FOREIGN KEY (user_id) REFERENCES users(id) ON DELETE CASCADE,
    CONSTRAINT uk_team_user UNIQUE (team_id, user_id)
);
```

#### 3）team_tasks

```sql
CREATE TABLE team_tasks (
    id BIGINT PRIMARY KEY AUTO_INCREMENT,
    team_id BIGINT NOT NULL,
    creator_id BIGINT NOT NULL,
    assignee_id BIGINT,
    title VARCHAR(100) NOT NULL,
    description TEXT,
    status VARCHAR(20) NOT NULL,
    priority VARCHAR(20) NOT NULL,
    due_at DATETIME NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_team_tasks_team FOREIGN KEY (team_id) REFERENCES teams(id) ON DELETE CASCADE,
    CONSTRAINT fk_team_tasks_creator FOREIGN KEY (creator_id) REFERENCES users(id) ON DELETE RESTRICT,
    CONSTRAINT fk_team_tasks_assignee FOREIGN KEY (assignee_id) REFERENCES users(id) ON DELETE SET NULL
);
```

### 3.3 为什么不直接改造 Lab1 的 `tasks` 表

建议保留 Lab1 的 `tasks` 表继续作为“个人任务表”，新增 `team_tasks` 作为“团队任务表”。原因如下：

1. **兼容性更好**：Lab1 的原有任务接口与前端可以继续使用；
2. **隔离性更强**：个人任务和团队任务的业务语义不同，不会因为字段混用导致越权逻辑复杂化；
3. **更利于答辩**：可以清楚解释“个人域”和“团队域”的区分；
4. **便于后续 Lab 扩展**：以后要对团队任务继续加评论、附件、历史记录时，单独扩展 `team_tasks` 更自然。

### 3.4 Owner 身份的保存方式

不建议在 `teams` 表中再加一个 `owner_id` 作为第二份真相。

更推荐：
- 团队创建后，直接在 `team_members` 中插入一条 `(team_id, creator_id, OWNER)` 记录；
- 团队中谁是 Owner，通过 `team_members.role` 判断。

这样可避免重复数据不同步的问题。

---

## 4. 角色与权限设计

### 4.1 角色枚举

后端建议新增枚举：

```java
public enum TeamRole {
    OWNER,
    ADMIN,
    MEMBER
}
```

### 4.2 权限边界

#### Member
- 可查看本团队全部团队任务
- 只能修改“分配给自己”的任务状态
- 不能创建任务
- 不能删除任务
- 不能修改任务标题、描述、优先级、负责人等字段
- 不能管理成员

#### Admin
- 拥有 Member 全部权限
- 可创建团队任务
- 可修改团队任务
- 可删除团队任务
- 可为团队任务分配负责人

#### Owner
- 拥有 Admin 全部权限
- 可添加成员
- 可将 Member 提升为 Admin
- 可将 Admin 降级为 Member

### 4.3 权限校验放在 Service 层

Controller 负责：
- 参数接收
- 基础参数校验
- 调用业务方法

Service 负责：
- 当前用户是否属于该团队
- 当前用户是否有该操作权限
- 当前修改是否越权
- 当前分配对象是否属于该团队

不建议把权限逻辑散在 Controller 中，否则后期会出现重复判断和漏判断。

### 4.4 权限校验建议抽成独立服务

建议新增：

```java
public interface TeamPermissionService {
    TeamMember requireMembership(long teamId, long userId);
    TeamMember requireAdmin(long teamId, long userId);
    TeamMember requireOwner(long teamId, long userId);
    void requireTaskAssignee(long teamId, long taskId, long userId);
}
```

好处：
- 权限规则集中；
- 各个 Service 可复用；
- 单元测试更容易写；
- 代码审查时容易证明“后端强校验”。

---

## 5. API 设计建议

### 5.1 原有接口保留

继续保留 Lab1 的个人任务接口：

- `GET /api/tasks`
- `GET /api/tasks/{id}`
- `POST /api/tasks`
- `PUT /api/tasks/{id}`
- `DELETE /api/tasks/{id}`

### 5.2 新增接口建议

#### 团队基础

- `GET /api/teams`：查询当前用户所在团队列表
- `POST /api/teams`：创建团队
- `GET /api/teams/{teamId}`：查询团队详情

#### 成员管理

- `GET /api/teams/{teamId}/members`：查询团队成员
- `POST /api/teams/{teamId}/members`：添加成员
- `PUT /api/teams/{teamId}/members/{userId}/role`：修改成员角色

#### 团队任务

- `GET /api/teams/{teamId}/tasks`：查询团队任务列表
- `GET /api/teams/{teamId}/tasks/{taskId}`：查询团队任务详情
- `POST /api/teams/{teamId}/tasks`：创建团队任务
- `PUT /api/teams/{teamId}/tasks/{taskId}`：管理员/拥有者更新团队任务完整信息
- `DELETE /api/teams/{teamId}/tasks/{taskId}`：删除团队任务
- `PATCH /api/teams/{teamId}/tasks/{taskId}/status`：成员仅修改自己的任务状态

#### 聚合视图

- `GET /api/my-tasks`：当前用户“个人任务 + 分配给自己的团队任务”聚合列表

### 5.3 为什么单独拆出状态修改接口

如果让 Member 也走 `PUT /api/teams/{teamId}/tasks/{taskId}`，那么你们就要在一个接口里区分：
- 有些人可以改所有字段；
- 有些人只能改状态；
- 有些人根本不能改。

这会让代码和测试都变复杂。

因此更建议：
- **完整更新**：管理员/拥有者使用 `PUT`
- **仅改状态**：成员使用 `PATCH /status`

这样角色边界最清楚，答辩也更好讲。

---

## 6. 后端空模块初始化方案

以下初始化方案完全贴合你们当前 Spring Boot 分层。

### 6.1 建议新增的 entity

在 `backend/src/main/java/com/example/lab1/entity/` 下新增：

```text
Team.java
TeamMember.java
TeamTask.java
```

也可以把枚举拆为独立文件：

```text
TeamRole.java
TeamTaskStatus.java      // 若不复用 Task.Status
TeamTaskPriority.java    // 若不复用 Task.Priority
```

更推荐复用 Lab1 的 `Task.Status` 与 `Task.Priority`，减少重复定义。

### 6.2 建议新增的 repository

```text
TeamRepository.java
TeamMemberRepository.java
TeamTaskRepository.java
```

建议优先准备这些查询方法：

- `findById(...)`
- `findAllByUserId(...)` 或通过 JPQL / join 查询“我的团队”
- `findByTeamIdAndUserId(...)`
- `existsByTeamIdAndUserId(...)`
- `findAllByTeamId(...)`
- `findByIdAndTeamId(...)`
- `findAllByAssigneeId(...)`

### 6.3 建议新增的 dto

```text
TeamCreateRequest.java
AddTeamMemberRequest.java
UpdateTeamMemberRoleRequest.java
TeamTaskRequest.java
UpdateTeamTaskStatusRequest.java
TeamVO.java
TeamMemberVO.java
TeamTaskVO.java
MyTaskItemVO.java
```

说明：
- `TeamTaskRequest` 用于管理员/拥有者创建与完整更新任务；
- `UpdateTeamTaskStatusRequest` 单独用于成员改状态；
- `MyTaskItemVO` 用于 `/api/my-tasks` 聚合接口；
- VO 中建议额外带出 `canEdit / canDelete / canChangeStatus / canManageMembers` 等布尔字段，减少前端自行推理权限的复杂度。

### 6.4 建议新增的 service

```text
TeamService.java
TeamTaskService.java
MyTaskQueryService.java
TeamPermissionService.java
```

实现类：

```text
service/impl/TeamServiceImpl.java
service/impl/TeamTaskServiceImpl.java
service/impl/MyTaskQueryServiceImpl.java
service/impl/TeamPermissionServiceImpl.java
```

### 6.5 建议新增的 controller

```text
TeamController.java
TeamTaskController.java
MyTaskController.java
```

### 6.6 建议新增的方法骨架

#### TeamService

```java
public interface TeamService {
    long createTeam(long currentUserId, TeamCreateRequest request);
    List<TeamVO> listMyTeams(long currentUserId);
    TeamVO getTeam(long currentUserId, long teamId);
    List<TeamMemberVO> listMembers(long currentUserId, long teamId);
    void addMember(long currentUserId, long teamId, AddTeamMemberRequest request);
    void updateMemberRole(long currentUserId, long teamId, long targetUserId,
            UpdateTeamMemberRoleRequest request);
}
```

#### TeamTaskService

```java
public interface TeamTaskService {
    PageResult<TeamTaskVO> listTeamTasks(long currentUserId, long teamId, int page, int pageSize);
    TeamTaskVO getTeamTask(long currentUserId, long teamId, long taskId);
    long createTeamTask(long currentUserId, long teamId, TeamTaskRequest request);
    void updateTeamTask(long currentUserId, long teamId, long taskId, TeamTaskRequest request);
    void updateOwnAssignedTaskStatus(long currentUserId, long teamId, long taskId,
            UpdateTeamTaskStatusRequest request);
    void deleteTeamTask(long currentUserId, long teamId, long taskId);
}
```

#### MyTaskQueryService

```java
public interface MyTaskQueryService {
    PageResult<MyTaskItemVO> listMyTasks(long currentUserId, int page, int pageSize);
}
```

---

## 7. 后端初始化时要同步做掉的质量点

为了避免后面返工，空模块初始化时就要把这些规范一起立住。

### 7.1 DTO 参数校验

所有请求 DTO 第一版就加上注解，例如：

- `@NotBlank`
- `@Size`
- `@NotNull`
- `@Pattern`（如果你们用用户名字符串）

例如：

```java
@NotBlank(message = "团队名称不能为空")
@Size(max = 100, message = "团队名称长度不能超过 100")
private String name;
```

### 7.2 新增业务异常码

建议在 `ErrorCode.java` 中为 Lab2 增加：

```text
FORBIDDEN
TEAM_NOT_FOUND
TEAM_MEMBER_NOT_FOUND
TEAM_TASK_NOT_FOUND
ROLE_CONFLICT
TEAM_MEMBER_ALREADY_EXISTS
USER_NOT_IN_TEAM
ASSIGNEE_NOT_IN_TEAM
```

如果你们当前 `ErrorCode` 是枚举值有限，可以先扩充，再让 `GlobalExceptionHandler` 统一映射到合理的 HTTP 状态码。

### 7.3 统一异常响应

建议本轮顺手把这些状态码映射规范化：

- 参数错误：400
- 未登录：401
- 无权限：403
- 资源不存在：404
- 重复添加成员或角色冲突：409
- 服务器错误：500

### 7.4 Javadoc 不要最后再补

本次 Lab 明确要求至少两个类中的 public 方法有 Javadoc / Docstring。因此初始化 TeamService、TeamTaskService 时就把接口注释写好，后面只需补充细节。

---

## 8. 前端空模块初始化方案

### 8.1 建议新增的 API 文件

在 `frontend/src/api/` 下新增：

```text
team.js
teamTask.js
myTask.js
```

建议分别封装：

- 团队基础接口
- 团队成员与团队任务接口
- 我的聚合任务接口

### 8.2 建议新增的 store

在 `frontend/src/stores/` 下新增：

```text
team.js
myTask.js
```

其中：
- `team.js` 管团队列表、团队详情、成员列表、当前团队任务；
- `myTask.js` 管 `/api/my-tasks` 的聚合任务列表。

### 8.3 建议新增的页面

在 `frontend/src/views/` 下新增：

```text
MyTeamsView.vue
TeamSpaceView.vue
```

如果希望团队任务编辑更清晰，也可以再加：

```text
TeamTaskEditDialog.vue / TeamTaskEditForm.vue
```

但考虑到工作量，本轮也可以先把编辑写在 `TeamSpaceView.vue` 内部。

### 8.4 路由建议

在 `frontend/src/router/index.js` 中新增：

```text
/teams            -> 我的团队
/teams/:id        -> 团队空间
/my-tasks         -> 扩展后的聚合任务列表
```

同时建议：
- 登录后默认跳到 `/my-tasks` 或 `/tasks` 均可；
- 若想尽量少改 Lab1，可以保留 `/tasks` 作为原页面，再新增一个页签切到 `/my-tasks`；
- 更推荐直接把原 `/tasks` 页面升级为“个人 + 被分配团队任务”的聚合视图。

### 8.5 前端权限控制建议

前端只做“界面引导”和“按钮隐藏”，不要做最终安全保障。

建议后端在返回数据时给出：

```json
{
  "canEdit": true,
  "canDelete": false,
  "canChangeStatus": true,
  "canManageMembers": false
}
```

这样前端可以直接决定按钮显隐，不必重复推理角色逻辑。

---

## 9. Git 分支与分工建议

### 9.1 建议新增分支

在保留你们 Lab1 分支命名风格的基础上，建议 Lab2 使用：

```text
feature/lab2-init
feature/backend-team-membership
feature/backend-team-task
feature/frontend-teams
feature/frontend-team-space
feature/lab2-integration
```

### 9.2 组长职责建议

组长在 Lab2 中建议负责：

- 初始化新模块空骨架
- 补充 docs 文档
- 确定表结构与 API 契约
- 推动前后端字段统一
- 最终联调与集成
- CodeArts 质量门禁检查
- 报告材料收集

同时，组长最好亲自承担一个“能体现技术贡献”的模块，例如：
- `/api/my-tasks`
- `TeamPermissionService`
- Controller 单元测试或异常处理增强

### 9.3 提交策略

每人尽量保证至少 5 次 commit，自然拆分为：

1. 初始化文件
2. 补 entity/repository
3. 补 service
4. 补 controller/view
5. 修复 review / 补测试 / 补文档

这样后面实验报告里“最近 5 条 commit”也更好看。

---

## 10. 推荐开发顺序

### 第一阶段：初始化（组长主导）

1. 建立 `feature/lab2-init`
2. 在 `docs/` 中提交本说明文档
3. 明确 API 命名与字段命名
4. 新建后端空类与前端空文件
5. 补充数据库初始化脚本草案
6. 约定角色枚举与错误码

这一阶段的目标不是“功能完成”，而是：
- 大家可以并行开发；
- 不再反复问接口字段；
- 不再反复争论团队任务该怎么建模。

### 第二阶段：后端先行

先完成：
- 团队创建
- 团队成员增删改查中的“加成员 / 改角色 / 查成员”
- 团队任务 CRUD
- `/api/my-tasks`

### 第三阶段：前端联调

前端依次接：
- 我的团队
- 团队空间
- 扩展后的任务列表

### 第四阶段：质量收口

集中处理：
- HTTP 状态码
- 异常包装
- 参数校验
- Javadoc
- CodeArts 质量门禁
- 单元测试
- 报告截图材料


---


## 11. 结论

本组 Lab2 最重要的不是快速堆页面，而是先把“团队域”的骨架搭出来：

- **数据层**：`teams / team_members / team_tasks`
- **业务层**：`TeamService / TeamTaskService / TeamPermissionService / MyTaskQueryService`
- **接口层**：团队、成员、团队任务、聚合任务
- **前端层**：我的团队、团队空间、扩展任务列表

