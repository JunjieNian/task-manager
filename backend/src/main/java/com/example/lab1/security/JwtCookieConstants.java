package com.example.lab1.security;

/**
 * JWT 通过 HttpOnly Cookie 传递时的名称与路径约定（与 {@link JwtFilter}、登录/登出一致）。
 */
public final class JwtCookieConstants {

    /** 访问令牌 Cookie 名；前端脚本不可读，符合 G.WST.01。 */
    public static final String ACCESS_TOKEN = "access_token";

    /** 仅向 API 路径发送，避免非 API 请求携带 JWT。 */
    public static final String COOKIE_PATH = "/api";

    private JwtCookieConstants() {}
}
