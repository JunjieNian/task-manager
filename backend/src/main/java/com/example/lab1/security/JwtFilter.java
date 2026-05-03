package com.example.lab1.security;

import io.jsonwebtoken.JwtException;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

/**
 * JWT 认证过滤器：优先从 {@code Authorization: Bearer} 读取；否则从 HttpOnly Cookie
 * {@code access_token} 读取（与浏览器登录一致）。
 */
public class JwtFilter extends OncePerRequestFilter {

    private final JwtUtil jwtUtil;
    private final UserDetailsService userDetailsService;

    public JwtFilter(JwtUtil jwtUtil, UserDetailsService userDetailsService) {
        this.jwtUtil = jwtUtil;
        this.userDetailsService = userDetailsService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String token = resolveToken(request);
        if (token == null || token.isBlank()) {
            filterChain.doFilter(request, response);
            return;
        }
        try {
            if (!jwtUtil.validateToken(token)) {
                throw new JwtException("Invalid token");
            }

            String username = jwtUtil.getUsername(token);
            Long userId = jwtUtil.getUserId(token);

            // 加载 UserDetails（仅用于权限，实际我们更关注 userId）
            UserDetails userDetails = userDetailsService.loadUserByUsername(username);

            // 创建认证对象，principal 使用用户名（字符串），credentials 为空
            UsernamePasswordAuthenticationToken authentication =
                    new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());

            // 将 userId 和 username 存入 details，方便业务代码获取
            Map<String, Object> details = new HashMap<>();
            details.put("userId", userId);
            details.put("username", username);
            authentication.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            authentication.setDetails(details);  // 覆盖原始 details，保留 userId

            SecurityContextHolder.getContext().setAuthentication(authentication);
        } catch (JwtException e) {
            // token 无效，不设置认证，继续过滤链（后续会因无认证而被拒绝访问）
            logger.debug("JWT validation failed: " + e.getMessage());
        }

        filterChain.doFilter(request, response);
    }

    /**
     * 与 Postman/API 客户端兼容：Authorization 优先；否则读 Cookie（浏览器 + HttpOnly）。
     */
    private static String resolveToken(HttpServletRequest request) {
        String authHeader = request.getHeader("Authorization");
        if (authHeader != null && authHeader.startsWith("Bearer ")) {
            return authHeader.substring(7);
        }
        Cookie[] cookies = request.getCookies();
        if (cookies == null) {
            return null;
        }
        for (Cookie c : cookies) {
            if (JwtCookieConstants.ACCESS_TOKEN.equals(c.getName())) {
                return c.getValue();
            }
        }
        return null;
    }
}