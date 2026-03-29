package com.example.lab1.security;

import org.springframework.context.annotation.Primary;
import org.springframework.stereotype.Component;

/**
 * 开发用固定用户 ID，待认证模块完成后由基于 JWT 的实现替换（仍实现 {@link CurrentUserIdProvider}）。
 */
@Component
@Primary
public class MockCurrentUserIdProvider implements CurrentUserIdProvider {

    private static final long MOCK_USER_ID = 1L;

    @Override
    public long currentUserId() {
        return MOCK_USER_ID;
    }
}
