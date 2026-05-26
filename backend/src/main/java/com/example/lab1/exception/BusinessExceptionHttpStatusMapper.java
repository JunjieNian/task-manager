package com.example.lab1.exception;

import com.example.lab1.common.ErrorCode;

import org.springframework.http.HttpStatus;

/**
 * 将 {@link BusinessException} 的业务码映射为 HTTP 状态码，与 api.md §2.6 及 Lab2 联调约定一致。
 */
public final class BusinessExceptionHttpStatusMapper {

    private BusinessExceptionHttpStatusMapper() {}

    /**
     * @param code {@link ErrorCode} 中的业务码
     * @return 对应的 HTTP 状态（非成功场景）
     */
    public static HttpStatus toHttpStatus(int code) {
        return switch (code) {
            case ErrorCode.PARAM_ERROR -> HttpStatus.BAD_REQUEST;
            case ErrorCode.UNAUTHORIZED -> HttpStatus.UNAUTHORIZED;
            case ErrorCode.FORBIDDEN -> HttpStatus.FORBIDDEN;
            case ErrorCode.NOT_FOUND -> HttpStatus.NOT_FOUND;
            case ErrorCode.CONFLICT -> HttpStatus.CONFLICT;
            case ErrorCode.SERVER_ERROR -> HttpStatus.INTERNAL_SERVER_ERROR;
            case ErrorCode.NOT_TEAM_MEMBER,
                    ErrorCode.REQUIRE_ADMIN,
                    ErrorCode.REQUIRE_OWNER,
                    ErrorCode.NOT_TASK_ASSIGNEE -> HttpStatus.FORBIDDEN;
            case ErrorCode.TEAM_NOT_FOUND, ErrorCode.TEAM_TASK_NOT_FOUND -> HttpStatus.NOT_FOUND;
            case ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER -> HttpStatus.BAD_REQUEST;
            case ErrorCode.ALREADY_MEMBER -> HttpStatus.CONFLICT;
            // Lab3
            case ErrorCode.BLOCKED_BY_DEPENDENCY -> HttpStatus.CONFLICT;
            case ErrorCode.DEPENDENCY_CYCLE,
                    ErrorCode.DEPENDENCY_NOT_SAME_SCOPE,
                    ErrorCode.TRANSFER_TARGET_NOT_ADMIN -> HttpStatus.BAD_REQUEST;
            case ErrorCode.OWNER_CANNOT_LEAVE -> HttpStatus.FORBIDDEN;
            case ErrorCode.DEPENDENCY_NOT_FOUND -> HttpStatus.NOT_FOUND;
            default -> HttpStatus.BAD_REQUEST;
        };
    }
}
