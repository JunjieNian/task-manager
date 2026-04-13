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

    private ErrorCode() {}
}
