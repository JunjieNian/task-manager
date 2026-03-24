# 小组 Git 协作与开发规范

## 1. 分支模型
本项目采用简化版 GitFlow。

- `main`：稳定版本，仅用于里程碑版本发布
- `develop`：日常开发集成分支
- `feature/*`：功能开发分支
- `hotfix/*`：主分支热修复分支

---

## 2. 分支创建规则
- 所有功能开发必须从 `develop` 创建 `feature/*` 分支
- 不允许直接在 `main` 上开发
- 不允许直接在 `develop` 上提交功能代码
- 功能完成后通过 MR 合并到 `develop`
- 稳定后由组长将 `develop` 合并到 `main`

---

## 3. 分支命名规范
- `feature/project-init`
- `feature/backend-auth`
- `feature/backend-task`
- `feature/frontend-auth`
- `feature/frontend-task`
- `hotfix/xxx`

---

## 4. Commit Message 规范
统一采用以下格式：

- `feat(auth): implement login api`
- `feat(task): add task list api`
- `fix(task): prevent unauthorized access`
- `docs(readme): update startup guide`
- `chore(init): add project skeleton`

说明：
- `feat`：新功能
- `fix`：缺陷修复
- `docs`：文档更新
- `refactor`：重构
- `chore`：工程化或初始化修改

---

## 5. Merge Request 规范
所有功能分支合并必须通过 MR。

### MR 要求
- 源分支必须为 `feature/*` 或 `hotfix/*`
- 目标分支必须为 `develop` 或 `main`
- 标题清晰准确
- 描述中说明本次修改内容、影响范围和测试方法
- 至少有 1 位非作者成员进行审查

### 禁止行为
- 作者本人不自审
- 作者本人不自合并
- 未经审查直接向保护分支推送代码

---

## 6. 保护分支规则
- `main`：只允许组长推送/合并
- `develop`：只允许组长和副负责人推送/合并
- `master`：保留但不再使用，设置保护避免误操作
- `feature/*`：不设置保护，由对应成员自行开发

---

## 7. 开发提交要求
- 提交应频繁且小步
- 每次提交只解决一个相对独立的问题
- 不要长时间积累大量修改后一次性提交
- 每位成员需保证至少 5 次提交记录，便于实验报告截图

---

## 8. 代码审查要求
审查时重点关注以下方面：
- 命名是否清晰
- 是否符合统一技术方案
- 是否存在明显重复代码
- 是否破坏了接口一致性
- 是否有越权访问或数据隔离问题
- 是否有遗漏的异常处理

---

## 9. 日常协作约定
- 每天同步开发进度
- 开始开发前先同步最新 `develop`
- 合并前先拉取最新目标分支并处理冲突
- 联调期间及时同步字段、接口、错误码变动