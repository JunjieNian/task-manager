package com.example.lab1.dto;

import com.example.lab1.entity.TeamRole;

import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.Setter;

/**
 * 添加团队成员的请求体（Owner 专用）。
 * <p>
 * 前端可传 {@code userId} 或 {@code username} 二选一，Service 层统一解析。
 */
@Getter
@Setter
public class AddTeamMemberRequest {

    /** 用户 ID（与 username 二选一） */
    private Long userId;

    /** 用户名（与 userId 二选一，Service 层按用户名查出 ID） */
    private String username;

    /** 成员角色，默认 MEMBER */
    private TeamRole role;
}
