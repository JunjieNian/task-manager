package com.example.lab1.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * 最小安全配置：关闭 CSRF、会话无状态，当前全部放行以便本地联调。
 * <p>
 * 注意：若使用 {@code anyRequest().authenticated()} 却未提供 JWT / {@code UserDetailsService} 等完整认证体系，
 * Spring Security 在部分版本下会在启动期初始化失败。Member A 接入 JWT 后在此链上配置鉴权与过滤器即可。
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http.csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth.anyRequest().permitAll());
        return http.build();
    }
}
