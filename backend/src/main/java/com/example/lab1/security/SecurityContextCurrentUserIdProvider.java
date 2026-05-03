package com.example.lab1.security;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.exception.BusinessException;

import org.springframework.context.annotation.Profile;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * 基于 Spring SecurityContext 的当前用户 ID 提供者。
 * <p>
 * JwtFilter 会将 userId 写入 {@code Authentication.details}（Map），本类从中读取以支持任务的用户隔离。
 */
@Component
@Profile("!mock-user")
public class SecurityContextCurrentUserIdProvider implements CurrentUserIdProvider {

    @Override
    public long currentUserId() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null
                || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "未登录或登录状态已失效");
        }

        Object details = authentication.getDetails();
        if (!(details instanceof Map<?, ?> map)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "无法获取用户信息");
        }

        Object userIdObj = map.get("userId");
        if (!(userIdObj instanceof Number userIdNumber)) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户信息无效");
        }

        long userId = userIdNumber.longValue();
        if (userId <= 0) {
            throw new BusinessException(ErrorCode.UNAUTHORIZED, "用户信息无效");
        }
        return userId;
    }
}

