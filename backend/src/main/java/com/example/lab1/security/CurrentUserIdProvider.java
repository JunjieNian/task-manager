package com.example.lab1.security;

/**
 * 提供当前请求对应的用户主键。
 * <p>
 * Lab1 任务模块开发阶段使用桩实现；Member A 接入 JWT 后改为从 {@code SecurityContext} 解析即可。
 */
public interface CurrentUserIdProvider {

    /**
     * @return 当前用户 ID，须与 {@code users.id} 一致
     */
    long currentUserId();
}
