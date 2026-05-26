# Lab3-第4组实验报告

## 1 小组分工

年骏杰-24307140012（组长）：负责 `feature/lab3-init` 与 `feature/lab3-integration` 两个分支，完成 Lab3 初始化骨架（数据库增量、实体 / Repository / DTO / Service 接口、错误码与文档占位）、最终联调、质量门禁检查、README/文档收口、实验报告撰写与合并流程维护。

潘慕颜-24307140001：负责 `feature/backend-task-dependency` 分支，完成个人任务依赖与团队任务依赖的后端实现，包括依赖增删查、环检测、DONE 前置阻塞校验、删除任务时的依赖清理，以及对应单元测试与接口联调。

胡琪琳-22307130403：负责 `feature/backend-team-lifecycle` 分支，完成成员主动离开、Owner 移除成员、Owner 转让、团队解散、活动日志等生命周期相关后端实现，并补充事务一致性与权限异常路径测试。

黄奕郗-22307130376：负责 `feature/frontend-task-dependency` 分支，完成个人任务 / 团队任务依赖面板、前置 / 后继展示、添加 / 删除依赖交互、受阻状态提示、前端环检测友好提示等页面能力。

申昊立-24307140008：负责 `feature/frontend-team-lifecycle` 分支，完成团队空间中的离开团队、转让所有权、解散团队、未分配任务提示、活动日志展示等前端交互，并协助聚合页和导航层的联调。

---

## 2 需求确认与设计决策

Lab3 不是在 Lab2 之上简单“加几个接口”，而是在既有系统上引入复杂业务规则与演化约束。与 Lab1 的“最小可运行个人任务系统”、Lab2 的“团队协作与角色权限”相比，Lab3 的核心难点在于：**任务依赖会影响状态变更与删除行为，团队成员生命周期会影响任务负责人状态，Owner 相关操作需要更严格的边界控制，同时这些行为还必须具备可解释性与可审计性。**

因此，本组在编码前先完成了需求确认，并围绕四类核心问题做了统一设计决策。

### 2.1 删除任务时如何处理依赖关系

本组选择“**清理依赖关系 + 保留后继任务**”方案，而不是“禁止删除带依赖任务”或“级联删除后继任务”。

原因如下：

1. 若禁止删除，会让用户必须手工解除所有依赖，操作阻力较大；
2. 若级联删除后继任务，误操作代价过高，容易导致工作成果丢失；
3. 仅清理依赖、保留任务本体，更符合任务管理系统的用户心智，也更利于系统演化。

落地方式为：

- 数据库层通过 `ON DELETE CASCADE` 兜底；
- Service 层在真正删除任务前显式调用 `removeAllRelations(...)` 清理相关依赖边；
- 对团队任务额外写活动日志，并返回 `DependencyImpactVO` 供前端提示“已解除 N 条依赖”。

这样既保证了数据一致性，也保证了删除行为的可解释性。

### 2.2 成员离开 / 被移出后，其负责任务如何处理

本组选择“**自动取消负责人，任务保留为未分配状态**”。

原因如下：

1. 团队成员离开后，直接删除任务会造成业务信息丢失；
2. 自动转移给 Owner 或 Admin 虽然连续性较强，但责任归属会变得模糊；
3. 将 `assignee_id` 置为 `NULL`，由团队后续重新分配，更能忠实反映真实状态。

因此，在 `leaveTeam` 和 `removeMember` 两类操作中，系统会在同一事务内：

- 移除成员关系；
- 将其负责的 `team_tasks.assignee_id` 批量置空；
- 写入活动日志，说明有多少任务回退为“未分配”。

这项决策同时影响了前端展示逻辑：团队空间中“未分配”任务会以明显标签显示，提醒 Admin/Owner 后续处理。

### 2.3 Owner 是否可以直接离开团队

本组明确规定：**Owner 不能直接离开团队，必须先转让所有权，或显式解散团队。**

原因如下：

1. 团队必须始终存在唯一 Owner，不能进入“无负责人”状态；
2. 若在用户未确认的情况下自动转让给某个 Admin，会引入隐式规则，不利于解释；
3. 若 Owner 直接离开并顺带解散团队，则单步操作后果过于严重。

因此本组将“离开团队”和“解散团队”设计为两个语义不同的操作：

- `POST /api/teams/{teamId}/leave`：仅 Member/Admin 可用，Owner 调用会返回 `60308 OWNER_CANNOT_LEAVE`；
- `POST /api/teams/{teamId}/transfer-owner`：Owner 只能把所有权转给当前团队中的 Admin；
- `DELETE /api/teams/{teamId}`：Owner 显式解散团队。

这样既防止了误操作，也使权限边界在代码、接口与前端按钮上都保持一致。

### 2.4 是否引入团队活动日志

本组选择在 Lab3 中引入**简版团队活动日志**，而不是依赖应用日志或完全不提供可追溯能力。

原因如下：

1. Lab3 的操作开始具备跨对象副作用，例如“删任务同时清依赖”“离开团队同时 unassign 任务”；
2. 仅靠普通后端日志很难让普通组员在前端页面上理解发生了什么；
3. 活动日志既能提升系统可解释性，也有利于实验报告演示。

因此系统新增 `team_activities` 表与 `ActivityLogService`，并约定：

- 团队任务、成员、依赖、生命周期等关键写操作都在事务中记录日志；
- 前端通过 `GET /api/teams/{teamId}/activities` 拉取最近活动；
- 团队空间新增“活动日志”标签页。

该设计将“复杂业务规则”从黑盒行为变成可观测行为，是 Lab3 相比前两次实验的一个重要增量。

### 2.5 依赖建模：双表隔离 + 策略模式

本组延续 Lab2 的“**个人任务 / 团队任务双表隔离**”思路，不把所有依赖放进同一张表中，而是分别维护：

- `personal_task_dependencies`
- `team_task_dependencies`

原因如下：

1. 个人任务与团队任务在归属、权限、查询维度上天然不同；
2. 如果强行合表，就必须在大量查询和校验中不断判断 `scope`，复杂度会显著升高；
3. Lab2 已经通过 `tasks` 与 `team_tasks` 的隔离证明了这种设计在权限控制和演化上的好处。

在此基础上，系统进一步通过策略化方式复用算法：

- 业务层分别提供 `PersonalTaskDependencyService` 与 `TeamTaskDependencyService`；
- 环检测、拓扑相关算法收敛在 `DependencyGraphChecker` 工具类；
- “DONE 前置校验”“删除时清理依赖”在个人任务 / 团队任务两条链路上保持统一语义。

这使得系统既维持了边界隔离，又避免了重复造轮子。

### 2.6 增量影响分析

Lab3 的实现对 Lab1/Lab2 旧逻辑并不是“无侵入”的，而是发生了受控修改。主要影响如下：

| Lab3 改动 | 影响的旧逻辑 | 必须修改的原因 | 验证方式 |
|---|---|---|---|
| 任务依赖图模型 | Lab1 个人任务 `updateTask/deleteTask`；Lab2 团队任务 `updateTask/patchStatus/deleteTask` | 任务状态改为 `DONE` 前必须检查前置任务；删除任务时必须清理依赖边 | 依赖阻塞 409、删除后依赖清空、环依赖 400 |
| 成员离开 / 被移除 | Lab2 团队成员删除与团队任务负责人语义 | 成员离队后不能保留无效 `assignee_id` | leave/remove 后查看任务变为“未分配” |
| Owner 转让 / 解散 | Lab2 只有基础团队与成员概念，没有完整生命周期边界 | 需避免出现“无 Owner 团队”或隐式转让所有权 | Owner 直接 leave 返回 403；transfer 后角色互换；解散后 404 |
| 团队活动日志 | Lab2 写操作不可见，前端无法解释复杂副作用 | 复杂业务规则必须可追踪、可演示 | 团队空间“活动日志”标签页与 API 返回记录 |
| 前端交互补强 | Lab2 以前只需 CRUD，Lab3 需要展示依赖、阻塞、未分配、生命周期动作 | 如果前端不显式暴露入口，后端能力无法被用户使用 | 团队空间活动页、依赖抽屉、离开/转让/解散按钮、本次联调修复的快捷完成与依赖入口 |

总体上，Lab3 是一次“对旧系统保持兼容的演化”，而不是推倒重来：旧接口和核心数据模型仍然保留，但在关键节点上被更严格的规则约束。

---

## 3 开发过程

### 3.1 AI 辅助开发记录

本次 Lab3 继续使用了 Claude Code、Cursor、ChatGPT、Gemini、Codex 等 AI 工具，但使用方式相比 Lab1/Lab2 更偏向“**辅助分析与联调排错**”，而不是直接大段生成业务代码。

AI 主要帮助了以下工作：

1. **需求拆解与方案比较**：帮助我们对“删除任务如何处理依赖”“Owner 是否能直接 leave”“是否需要活动日志”等问题先做候选方案比较，再由人工定夺；
2. **样板骨架与注释生成**：辅助生成部分 DTO、Service 接口、Javadoc 草稿，降低初始化成本；
3. **测试用例补全**：帮助梳理环依赖、DONE 阻塞、跨团队拒绝、Owner 直接 leave 等边界场景；
4. **集成期问题定位**：在多分支合并后，AI 协助定位了前端依赖入口不直观、完成按钮交互不符合预期、依赖侧栏透明导致视觉混淆等问题。

AI 输出与人工修改方面，本组仍坚持与前两次实验相同的原则：**AI 只负责提速，不负责拍板**。例如：

- 在依赖功能实现中，AI 能快速给出“前端也做一层环检测”的建议，但具体如何与后端 `60306 DEPENDENCY_CYCLE` 错误码配合、怎样避免误导用户，仍需人工统一前后端契约；
- 在团队生命周期实现中，AI 会建议把 leave / remove / transfer / dissolve 分散到多个 Service，但本组最终决定用 `TeamLifecycleService` 集中事务边界，以保证副作用一致；
- 在联调期，AI 虽能提示抽屉背景透明的样式来源，但最终修复仍需人工回到全局主题文件中定位具体覆盖层级。

因此，Lab3 阶段的 AI 更像“代码讨论伙伴”和“问题定位助手”，而非直接的最终提交者。

### 3.2 合并请求截图

建议在本节插入一张最能代表 Lab3 收口过程的合并请求截图，例如：

- `feature/backend-task-dependency -> develop`
- `feature/backend-team-lifecycle -> develop`
- 或 `feature/lab3-integration -> develop`

【截图留白 S1：合并请求页面（源分支、目标分支、Commit 列表、Review 状态）】

### 3.3 每位成员最近 5 条 Commit 截图

年骏杰-24307140012：

【截图留白 S2：组长最近 5 条 Commit】

潘慕颜-24307140001：

【截图留白 S3：潘慕颜最近 5 条 Commit】

胡琪琳-22307130403：

【截图留白 S4：胡琪琳最近 5 条 Commit】

黄奕郗-22307130376：

【截图留白 S5：黄奕郗最近 5 条 Commit】

申昊立-24307140008：

【截图留白 S6：申昊立最近 5 条 Commit】

---

## 4 代码整洁之道

本组在 Lab3 中继续强调“接口职责清晰、注释可读、算法与业务分离”的代码整洁原则。

第一，Service 接口层统一补充 Javadoc，将复杂业务规则直接写进方法语义中，避免后续维护者只能去读实现猜测行为。例如：

- `ActivityLogService.java` 明确说明日志写入方、读取方以及事务边界；
- `TeamLifecycleService.java` 明确说明 leave、removeMember、transferOwner、dissolveTeam 四类操作的业务边界与副作用；
- `TeamTaskDependencyService.java` 明确说明 DONE 前置校验、删除时清依赖等规则。

第二，在实现层将“业务规则”和“图算法”分离：

- 依赖关系的权限校验、归属校验放在对应 Service 中；
- 环检测算法下沉到 `DependencyGraphChecker`，避免 Controller/Service 中散落 DFS 细节；
- 前端依赖展示统一收敛到 `TaskDependencyPanel.vue` 组件中，减少页面重复代码。

第三，文档与代码同步维护。Lab3 中不仅实现了代码，还同步补充了：

- `docs/lab3_dev_plan.md`
- `docs/lab3_decisions.md`
- `docs/api.md`
- `docs/database.md`
- `docs/team-rule.md`

使“实现、接口、数据库、设计决策”四条线索保持一致。

截图 1：`ActivityLogService.java`

【截图留白 S7：`backend/src/main/java/com/example/lab1/service/ActivityLogService.java`，展示类注释与 public 方法 Javadoc】

截图 2：`TeamLifecycleService.java`

【截图留白 S8：`backend/src/main/java/com/example/lab1/service/TeamLifecycleService.java`，展示类注释与 public 方法 Javadoc】

---

## 5 代码质量检查

Lab3 阶段的代码质量控制主要体现在三方面：

1. **分支级 Review**：所有功能分支均通过 MR 合并，不允许直接向保护分支提交；
2. **质量门禁**：通过 CodeArts / 持续集成平台检查编译、静态分析、测试结果；
3. **回归测试与构建检查**：后端围绕依赖与生命周期补充了大量测试，前端最终版本能够稳定构建。

从仓库现有 `backend/target/surefire-reports` 汇总结果看，当前后端测试报告中共包含 **318** 个测试用例，**0 Failures、0 Errors、11 Skipped**；其中与 Lab3 直接相关的测试覆盖了：

- 依赖添加 / 删除 / 查询；
- 环依赖检测；
- DONE 前置阻塞；
- 删除任务时的依赖清理；
- leave / transferOwner / dissolveTeam 的正常与异常路径；
- Web 层 200 / 400 / 403 / 404 契约。

前端方面，当前版本可以通过 `npm run build` 构建，说明本次依赖面板、生命周期按钮、快捷完成按钮等联调修复没有破坏整体打包流程。

【截图留白 S9：CodeArts 质量门禁通过页面】

---

## 6 防御性编程

### 6.1 后端参数校验

Lab3 新增接口并没有直接信任前端传参，而是在 DTO 层继续做约束。例如：

- `AddDependencyRequest.java` 对 `dependsOnTaskId` 使用 `@NotNull` 与 `@Positive`；
- `TransferOwnerRequest.java` 对新 Owner 的用户 ID 做非空与正整数校验；
- Controller 层统一配合 `@Valid` 使用，在请求进入业务层前就拦截掉明显非法输入。

这样能尽早发现问题，也能避免非法参数进入业务核心逻辑。

【截图留白 S10：`backend/src/main/java/com/example/lab1/dto/AddDependencyRequest.java` 参数校验注解】

### 6.2 异常包装

Lab3 新增的错误码较多，包括：

- `60305 BLOCKED_BY_DEPENDENCY`
- `60306 DEPENDENCY_CYCLE`
- `60307 DEPENDENCY_NOT_SAME_SCOPE`
- `60308 OWNER_CANNOT_LEAVE`
- `60309 TRANSFER_TARGET_NOT_ADMIN`
- `60404 DEPENDENCY_NOT_FOUND`

系统没有把这些异常散落地处理，而是继续通过：

- `GlobalExceptionHandler.java`
- `BusinessExceptionHttpStatusMapper.java`

统一转换为前端可消费的 `code + message + data` 响应结构，并映射为合理的 HTTP 状态码（400 / 403 / 404 / 409）。

【截图留白 S11：`GlobalExceptionHandler.java` 与 `BusinessExceptionHttpStatusMapper.java` 的异常映射逻辑】

### 6.3 错误 API 调用响应

以下几类错误是 Lab3 最能体现“复杂规则”的 API 响应：

截图 A — 环依赖 400：

【截图留白 S12-A：Postman / Apifox 中显示 400 + `60306 DEPENDENCY_CYCLE`】

截图 B — 前置未完成阻塞 409：

【截图留白 S12-B：Postman / Apifox 中显示 409 + `60305 BLOCKED_BY_DEPENDENCY`】

截图 C — 解散后访问团队资源 404：

【截图留白 S12-C：Postman / Apifox 中显示 404 + `60401 TEAM_NOT_FOUND`】

截图 D — Owner 直接 leave 403：

【截图留白 S12-D：Postman / Apifox 中显示 403 + `60308 OWNER_CANNOT_LEAVE`】

---

## 7 单元测试

### 7.1 Service 层单元测试

Lab3 的 Service 层测试重点覆盖了“依赖图规则 + 生命周期副作用”。

其中，`TeamTaskDependencyServiceImplTest.java` 对以下场景做了较完整覆盖：

- Admin 正常添加团队任务依赖；
- Member 越权添加依赖被拒绝；
- 反向边导致环依赖时抛出 `DEPENDENCY_CYCLE`；
- 列出前置任务时读取标题、状态等展示信息；
- 存在未完成前置任务时 `requireAllPredecessorsDone` 抛出 `BLOCKED_BY_DEPENDENCY`；
- 删除任务前的 `removeAllRelations` 返回正确受影响计数。

此外，`TeamLifecycleServiceImplTest.java` 对 leave、removeMember、transferOwner、dissolveTeam 的事务边界和异常路径也做了单元级验证。

【截图留白 S13：`backend/src/test/java/com/example/lab1/service/TeamTaskDependencyServiceImplTest.java`】

### 7.2 Controller 层单元测试

Web 层测试重点保证“接口契约与错误码一致性”。

例如 `TeamLifecycleControllerWebTest.java` 明确验证了：

- `POST /leave` 正常返回 200；
- Owner 调 `leave` 返回 403；
- `POST /transfer-owner` 正常返回 200；
- 目标不是 Admin 返回 400；
- 非 Owner 调转让接口返回 403；
- 解散成功返回 200，团队不存在返回 404。

这类测试确保前端在对接时可以稳定依赖既定错误码，而不会因为异常映射不一致而出现联调偏差。

【截图留白 S14：`backend/src/test/java/com/example/lab1/controller/TeamLifecycleControllerWebTest.java`】

---

## 8 端到端验证与系统演化结果

从最终联调结果看，Lab3 在保留 Lab1/Lab2 既有能力的基础上，已经完成了以下关键演化：

1. **任务依赖可视化与可操作化**：个人任务和团队任务都能查看前置 / 后继关系，支持添加 / 删除依赖，并在存在未完成前置任务时展示阻塞提示；
2. **状态变更受依赖约束**：任务不能在前置任务未完成时直接标记为 DONE；
3. **删除任务不会破坏系统一致性**：被删任务相关依赖边会被清理，但后继任务保留；
4. **团队成员生命周期更完整**：成员离开或被移除后，任务会自动回退为“未分配”；
5. **Owner 边界更清晰**：Owner 不能直接离开，只能先转让或显式解散团队；
6. **系统行为可解释**：团队活动日志能把依赖变更、成员变动、生命周期操作展示出来；
7. **前端交互更贴近用户心智**：在最终集成中，系统补齐了快捷完成按钮、显式依赖入口，并修复了依赖侧栏背景透明导致的可读性问题。

若按 Lab3 要求做完整演示，建议依次验证以下流程：

1. 创建任务 A、B；
2. 为 B 添加依赖 A；
3. 在 A 未完成时将 B 设为 DONE，验证被阻塞；
4. 完成 A 后再次完成 B，验证放行；
5. 删除 A，验证 B 保留且依赖列表清空；
6. 创建团队，加入 Admin / Member；
7. Owner 转让所有权给 Admin，验证角色变化；
8. 原 Owner 再尝试 leave / dissolve 的权限变化；
9. 解散团队，验证团队资源全部返回 404；
10. 查看活动日志，确认依赖、成员、生命周期操作均有记录。

---

## 附录：截图采集操作说明（交报告前可删除）

> 本附录用于指导补截图。若最终提交 Word/PDF 版实验报告，可在截图全部补齐后删除本附录。

| 截图编号 | 需要插入的内容 | 操作方法 |
|---|---|---|
| S1 | 合并请求截图 | 打开 GitLab / CodeArts 仓库页面，进入 `Merge Requests`，选择一个代表性 MR（建议 `feature/lab3-integration -> develop` 或某个核心 feature 分支），截图时保留：源分支、目标分支、Commit 列表、Review/审批状态。 |
| S2-S6 | 每位成员最近 5 条 Commit | 建议直接在 GitLab/CodeArts 的 `Repository -> Commits` 页面按作者筛选截图；若用命令行，可执行 `git log --author=\"姓名关键字\" --oneline -5`。若本地 Git author 没有规范配置，以平台页面显示的提交人为准。 |
| S7 | `ActivityLogService.java` Javadoc | 在 IDE 中打开 `backend/src/main/java/com/example/lab1/service/ActivityLogService.java`，滚到类注释和两个 public 方法注释，让文件路径与注释内容同时出现在截图中。 |
| S8 | `TeamLifecycleService.java` Javadoc | 在 IDE 中打开 `backend/src/main/java/com/example/lab1/service/TeamLifecycleService.java`，展示类注释及 `leaveTeam/removeMember/transferOwner/dissolveTeam` 方法注释。 |
| S9 | 质量门禁通过截图 | 在 CodeArts / CI 平台打开最近一次成功构建，进入“代码检查 / 质量门禁 / 测试结果”页面，截图中要能看到“通过 / Passed / Success”等标识。 |
| S10 | 参数校验代码截图 | 在 IDE 中打开 `backend/src/main/java/com/example/lab1/dto/AddDependencyRequest.java`，展示 `@NotNull` 和 `@Positive` 注解；如果希望更体现生命周期能力，也可改截 `TransferOwnerRequest.java`。 |
| S11 | 异常包装代码截图 | 在 IDE 中同时打开 `GlobalExceptionHandler.java` 和 `BusinessExceptionHttpStatusMapper.java`，展示 `BusinessException` 的统一处理以及 Lab3 错误码到 HTTP 状态码的映射。 |
| S12-A | 环依赖 400 | **建议用 Postman / Apifox。** 先登录一个普通用户；创建两个个人任务 A、B；调用 `POST /api/tasks/{B}/dependencies`，请求体 `{\"dependsOnTaskId\": A}`；再调用 `POST /api/tasks/{A}/dependencies`，请求体 `{\"dependsOnTaskId\": B}`；第二次请求应返回 400 与 `60306`。 |
| S12-B | 前置未完成阻塞 409 | **建议用 Postman / Apifox。** 方案一（个人任务）：创建个人任务 A、B，给 B 添加前置 A，在 A 仍非 DONE 时用 `PUT /api/tasks/{B}` 把 `status` 设为 `DONE`，应返回 409 与 `60305`；方案二（更方便）：在团队中创建并指派任务，使用 `PATCH /api/teams/{teamId}/tasks/{taskId}/status` 仅传 `{\"status\":\"DONE\"}`。 |
| S12-C | 解散后访问团队资源 404 | 先以 Owner 身份调用 `DELETE /api/teams/{teamId}` 解散团队，再访问 `GET /api/teams/{teamId}/activities` 或 `GET /api/teams/{teamId}/tasks`，应返回 404 与 `60401`。注意这张图要在解散之后立即截。 |
| S12-D | Owner 直接 leave 403 | 在团队尚未解散前，以 Owner 身份调用 `POST /api/teams/{teamId}/leave`，应返回 403 与 `60308 OWNER_CANNOT_LEAVE`。建议在解散前先截这张图，或专门准备第二个团队用于该错误场景。 |
| S13 | Service 层单测代码截图 | 在 IDE 中打开 `backend/src/test/java/com/example/lab1/service/TeamTaskDependencyServiceImplTest.java`，建议截取 `AddDependency` 或 `BlocksDone` 相关测试方法，让类名、断言与业务场景同时可见。 |
| S14 | Controller 层单测代码截图 | 在 IDE 中打开 `backend/src/test/java/com/example/lab1/controller/TeamLifecycleControllerWebTest.java`，建议截取 `leave_AsOwner_Returns403`、`transferOwner_TargetNotAdmin_Returns400` 或 `dissolve_TeamNotFound_Returns404`。 |

### 错误 API 截图的通用准备步骤

1. 启动后端服务与前端服务；
2. 准备至少 3 个账号：Owner、Admin、Member；
3. 用 Owner 创建一个团队，把 Admin 和 Member 加入团队，并把其中一人提升为 Admin；
4. 若要演示团队任务阻塞与团队生命周期错误，建议再创建 2 个团队任务用于依赖场景；
5. 若要演示个人任务环依赖，建议再创建 2 个个人任务用于依赖场景；
6. Postman / Apifox 中先调用登录接口，让 Cookie 或会话保持有效，再继续调用受保护接口。

### 建议的截图顺序

为了避免前后依赖冲突，建议按照下面顺序采集错误 API 图：

1. 先截 `S12-D`（Owner 直接 leave 403）；
2. 再截 `S12-A`（环依赖 400）；
3. 再截 `S12-B`（阻塞 409）；
4. 最后截 `S12-C`（解散后 404），因为这一步会把团队直接删除。
