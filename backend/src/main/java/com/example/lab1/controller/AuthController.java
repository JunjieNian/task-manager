package com.example.lab1.controller;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.common.Result;
import com.example.lab1.dto.LoginRequest;
import com.example.lab1.dto.LoginResponse;
import com.example.lab1.dto.RegisterRequest;
import com.example.lab1.dto.UserVO;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.service.AuthService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.bind.annotation.*;

/**
 * 认证控制器，提供注册、登录、获取当前用户信息接口。
 * 对应 api.md 第 5 节。
 */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    /**
     * 用户注册。
     * POST /api/auth/register
     */
    @PostMapping("/register")
    public Result<Map<String, Object>> register(@Valid @RequestBody RegisterRequest request) {
        UserVO user = authService.register(request);
        Map<String, Object> data = Map.of(
            "userId", user.getId(),
            "username", user.getUsername()
        );
        return Result.success("注册成功", data);
    }

    /**
     * 用户登录。
     * POST /api/auth/login
     */
    @PostMapping("/login")
    public Result<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        LoginResponse response = authService.login(request);
        return Result.success("登录成功", response);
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
}
