package com.example.lab1.dto;

import com.example.lab1.entity.TeamRole;

import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.Setter;

/**
 * 添加团队成员的请求体（Owner 专用）。
 */
@Getter
@Setter
public class AddTeamMemberRequest {

    @NotNull(message = "用户 ID 不能为空")
    private Long userId;

    @NotNull(message = "成员角色不能为空")
    private TeamRole role;
}
