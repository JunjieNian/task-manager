package com.example.lab1.security;

/**
 * 开发阶段使用的固定用户 ID 实现类（由 {@link MockCurrentUserIdProviderConfiguration} 注册为 Bean）。
 * <p>
 * 勿在此类上使用 {@code @Component} 与 {@code @ConditionalOnMissingBean} 组合：Spring 对「自身为实现类型」的
 * 组件做 MissingBean 判断时可能误判，导致 Bean 未注册。应通过配置类的 {@code @Bean} 方法注册。
 */
public class MockCurrentUserIdProvider implements CurrentUserIdProvider {

    private static final long MOCK_USER_ID = 1L;

    @Override
    public long currentUserId() {
        return MOCK_USER_ID;
    }
}
