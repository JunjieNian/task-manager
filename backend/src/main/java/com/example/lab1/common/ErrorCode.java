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

    private ErrorCode() {}
}
