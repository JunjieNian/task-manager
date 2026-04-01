package com.example.lab1.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * JWT 认证过滤器：从请求头提取 Bearer token，校验成功后写入 SecurityContext。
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
        String authHeader = request.getHeader("Authorization");
        if (authHeader == null || !authHeader.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = authHeader.substring(7);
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
}