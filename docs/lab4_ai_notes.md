# Lab4 AI 协作记录（第 4 组）

> 本文件用于沉淀 Lab4 的 AI 使用原始素材，后续整理进实验报告。

建议按下表持续记录：

| 日期 | AI 工具 | 使用场景 | 关键 Prompt 摘要 | AI 输出问题 | 人工修改说明 |
|---|---|---|---|---|---|
| 2026-06-09 | Codex CLI | 成员 E 质量收口：阅读 Lab4 分工、补个人任务日志测试、补回归门禁与测试文档 | “删除 Lab3，拉取 develop，阅读 docs/lab4 开发文档，完成成员 E 任务，至少两次提交并推送远端” | 初始环境 `PATH` 中没有 Maven，需切换到 `/datacenter/ALEX_undergraduate/workspaces/njj20060901` 下提供的 JDK17 与 Maven；自动化测试应避免只覆盖团队日志，需补个人日志与 Lab1~Lab3 回归 | 新增 `TaskServiceImplTest` 业务层日志断言；新增 `Lab4QualityCoverageIntegrationTest` 覆盖 TC-09、TC-13 与 Lab1~Lab3 回归；同步 `docs/lab4_test_cases.md` 截图清单与运行结果 |
