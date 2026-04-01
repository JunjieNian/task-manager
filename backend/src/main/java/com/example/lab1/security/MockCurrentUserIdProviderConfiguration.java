package com.example.lab1.security;

import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Profile;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;

/**
 * 在非生产环境注册 {@link MockCurrentUserIdProvider}；生产环境（{@code prod}）不加载，须由认证模块提供
 * {@link CurrentUserIdProvider}。
 * <p>
 * 使用 {@code @Bean} + {@code @ConditionalOnMissingBean}，避免在实现类上标注条件注解导致的注册失败。
 * {@code @Order(LOWEST_PRECEDENCE)} 使本配置尽量晚于其他 {@code @Configuration} 处理，便于认证模块先注册真实
 * {@link CurrentUserIdProvider}，从而稳定命中 {@code @ConditionalOnMissingBean}。
 * <p>
 * <b>合并认证分支时：</b>若真实实现与 Mock 同时存在且顺序异常，应关闭本类（删类、{@code @Profile} 互斥，或
 * {@code @SpringBootApplication(exclude = ...)}），避免两个 {@code CurrentUserIdProvider} 或未注册 JWT 实现。
 */
@Configuration
@Profile("mock-user")
@Order(Ordered.LOWEST_PRECEDENCE)
public class MockCurrentUserIdProviderConfiguration {

    @Bean
    @ConditionalOnMissingBean(CurrentUserIdProvider.class)
    public CurrentUserIdProvider mockCurrentUserIdProvider() {
        return new MockCurrentUserIdProvider();
    }
}
