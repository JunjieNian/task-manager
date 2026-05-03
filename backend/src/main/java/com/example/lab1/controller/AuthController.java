package com.example.lab1.controller;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.common.Result;
import com.example.lab1.dto.LoginRequest;
import com.example.lab1.dto.LoginResponse;
import com.example.lab1.dto.LoginResponseBody;
import com.example.lab1.dto.RegisterRequest;
import com.example.lab1.dto.UserVO;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.security.JwtCookieConstants;
import com.example.lab1.security.JwtUtil;
import com.example.lab1.service.AuthService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

import java.io.Serializable;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 认证控制器，提供注册、登录、获取当前用户信息接口。
 * 对应 api.md 第 5 节。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;
    private final JwtUtil jwtUtil;

    public AuthController(AuthService authService, JwtUtil jwtUtil) {
        this.authService = authService;
        this.jwtUtil = jwtUtil;
    }

    /**
     * 用户注册。
     * POST /api/auth/register
     */
    @PostMapping("/register")
    public Result<LinkedHashMap<String, Object>> register(@Valid @RequestBody RegisterRequest request) {
        UserVO user = authService.register(request);
        LinkedHashMap<String, Object> data = new LinkedHashMap<>();
        data.put("userId", user.getId());
        data.put("username", user.getUsername());
        return Result.success("注册成功", data);
    }

    /**
     * 用户登录。
     * <p>
     * JWT 通过 {@code Set-Cookie} 下发（HttpOnly、Path=/api），响应体 {@code data} 中**不包含** token 字符串，
     * 以满足不在浏览器脚本可读写存储中保存敏感凭证的要求。
     * POST /api/auth/login
     */
    @PostMapping("/login")
    public ResponseEntity<Result<LoginResponseBody>> login(
            @Valid @RequestBody LoginRequest request, HttpServletRequest httpRequest) {
        LoginResponse loginResult = authService.login(request);
        ResponseCookie cookie = buildAccessTokenCookie(loginResult.getToken(), httpRequest);
        LoginResponseBody body = new LoginResponseBody(loginResult.getUser());
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, cookie.toString())
                .body(Result.success("登录成功", body));
    }

    /**
     * 登出：清除访问令牌 Cookie（与登录 Path/属性一致）。
     * POST /api/auth/logout
     */
    @PostMapping("/logout")
    public ResponseEntity<Result<Serializable>> logout(HttpServletRequest httpRequest) {
        ResponseCookie clear = clearAccessTokenCookie(httpRequest);
        return ResponseEntity.ok()
                .header(HttpHeaders.SET_COOKIE, clear.toString())
                .body(Result.successWithoutData("已退出登录"));
    }

    /**
     * 获取当前登录用户信息。
     * GET /api/auth/me
     */
    @GetMapping("/me")
    public Result<UserVO> getCurrentUser() {
        Long userId = extractUserIdFromSecurityContext();
        UserVO user = authService.getCurrentUser(userId);
        return Result.success(user);
    }

    /**
     * 从 Spring Security 上下文中提取当前登录用户 ID。
     * 该 ID 由 JwtFilter 存入 Authentication 的 details 中。
     *
     * @return 当前用户 ID
     * @throws BusinessException 如果未登录或无法提取用户 ID
     */
    private Long extractUserIdFromSecurityContext() {
        var authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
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

    private ResponseCookie buildAccessTokenCookie(String rawToken, HttpServletRequest request) {
        return ResponseCookie.from(JwtCookieConstants.ACCESS_TOKEN, rawToken)
                .httpOnly(true)
                .path(JwtCookieConstants.COOKIE_PATH)
                .maxAge(Duration.ofMillis(jwtUtil.getExpirationMillis()))
                .sameSite("Lax")
                .secure(request.isSecure())
                .build();
    }

    private static ResponseCookie clearAccessTokenCookie(HttpServletRequest request) {
        return ResponseCookie.from(JwtCookieConstants.ACCESS_TOKEN, "")
                .httpOnly(true)
                .path(JwtCookieConstants.COOKIE_PATH)
                .maxAge(0)
                .sameSite("Lax")
                .secure(request.isSecure())
                .build();
    }
}
