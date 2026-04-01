package com.example.lab1.service;

import com.example.lab1.dto.LoginRequest;
import com.example.lab1.dto.LoginResponse;
import com.example.lab1.dto.RegisterRequest;
import com.example.lab1.dto.UserVO;

/**
 * 认证业务接口，对应 api.md §5。
 */
public interface AuthService {

    /**
     * 用户注册。
     *
     * @param request 注册请求
     * @return 注册成功的用户信息
     * @throws com.example.lab1.exception.BusinessException 若用户名已存在或参数无效
     */
    UserVO register(RegisterRequest request);

    /**
     * 用户登录，验证凭据并签发 JWT。
     *
     * @param request 登录请求
     * @return 包含 token 和用户信息的响应
     * @throws com.example.lab1.exception.BusinessException 若用户名或密码错误
     */
    LoginResponse login(LoginRequest request);

    /**
     * 根据用户 ID 获取当前登录用户信息。
     *
     * @param userId 当前登录用户 ID
     * @return 用户视图对象
     * @throws com.example.lab1.exception.BusinessException 若用户不存在（理论上不应发生）
     */
    UserVO getCurrentUser(Long userId);
}