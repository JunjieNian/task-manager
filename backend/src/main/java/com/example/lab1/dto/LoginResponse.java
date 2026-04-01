package com.example.lab1.dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.Setter;

/**
 * 登录响应，对应 api.md §5.2 中的 data 字段。
 */
@Getter
@Setter
@AllArgsConstructor
public class LoginResponse {

    private String token;
    private String tokenType = "Bearer";
    private UserVO user;

    /**
     * 便捷构造方法。
     *
     * @param token JWT 令牌
     * @param user  用户信息
     */
    public LoginResponse(String token, UserVO user) {
        this.token = token;
        this.user = user;
    }
}
