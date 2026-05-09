package com.example.lab1.common;

/**
 * 业务错误码，对应 api.md 第 3 节定义
 */
public final class ErrorCode {

    public static final int SUCCESS    = 0;      // 成功
    public static final int PARAM_ERROR = 40000; // 参数错误
    public static final int UNAUTHORIZED = 40100; // 未认证 / token 无效
    public static final int FORBIDDEN  = 40300;  // 无权限
    public static final int NOT_FOUND  = 40400;  // 资源不存在
    public static final int CONFLICT   = 40900;  // 资源冲突（如用户名重复）
    public static final int SERVER_ERROR = 50000; // 服务器内部错误

    // ------------------------------------------------------------------
    // Lab2 错误码预留（60xxx 段，避免与 Lab1 冲突）
    // ------------------------------------------------------------------
    /** 不是团队成员，无权访问 */
    public static final int NOT_TEAM_MEMBER   = 60301;
    /** 权限不足，需要 Admin 或 Owner */
    public static final int REQUIRE_ADMIN     = 60302;
    /** 权限不足，需要 Owner */
    public static final int REQUIRE_OWNER     = 60303;
    /** 任务未分配给当前用户，无权修改状态 */
    public static final int NOT_TASK_ASSIGNEE = 60304;
    /** 用户已是团队成员，不能重复添加 */
    public static final int ALREADY_MEMBER    = 60901;
    /** 团队不存在 */
    public static final int TEAM_NOT_FOUND    = 60401;
    /** 团队任务不存在 */
    public static final int TEAM_TASK_NOT_FOUND = 60402;
    /** 指派的负责人不是该团队成员 */
    public static final int ASSIGNEE_NOT_TEAM_MEMBER = 60403;

    // ------------------------------------------------------------------
    // Lab3 错误码（追加，不动 Lab1/Lab2 既有码）
    // 设计依据：docs/lab3_dev_plan.md §4.2
    // ------------------------------------------------------------------
    /** 目标状态为 DONE，但仍有未完成的前置任务 */
    public static final int BLOCKED_BY_DEPENDENCY     = 60305;
    /** 添加依赖将导致环 */
    public static final int DEPENDENCY_CYCLE          = 60306;
    /** 依赖不在同一作用域（个人/团队不能跨类型，团队任务不能跨团队） */
    public static final int DEPENDENCY_NOT_SAME_SCOPE = 60307;
    /** Owner 不能直接调用 leave，需先转让所有权或解散团队 */
    public static final int OWNER_CANNOT_LEAVE        = 60308;
    /** 转让 Owner 时目标用户必须是该团队 Admin */
    public static final int TRANSFER_TARGET_NOT_ADMIN = 60309;
    /** 依赖关系不存在（删除不存在的依赖） */
    public static final int DEPENDENCY_NOT_FOUND      = 60404;

    private ErrorCode() {}
}
