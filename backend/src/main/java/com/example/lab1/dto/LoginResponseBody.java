package com.example.lab1.dto;

import lombok.Getter;

import java.io.Serializable;

/**
 * 登录成功时响应体中的 {@code data}：仅含用户信息与类型说明，**不包含** JWT 字符串。
 * <p>
 * JWT 由服务端通过 {@code Set-Cookie}（HttpOnly）下发，避免写入 localStorage/sessionStorage。
 */
@Getter
public class LoginResponseBody implements Serializable {

    private static final long serialVersionUID = 1L;

    private final String tokenType;
    private final UserVO user;

    public LoginResponseBody(UserVO user) {
        this.tokenType = "Bearer";
        this.user = user;
    }
}
