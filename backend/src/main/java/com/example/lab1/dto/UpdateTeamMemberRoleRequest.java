package com.example.lab1.dto;

import com.example.lab1.entity.TeamRole;

import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.Setter;

/**
 * 修改团队成员角色的请求体（Owner 专用）。
 * <p>
 * 与「成员修改任务状态」的接口完全分开，不走同一个更新入口。
 */
@Getter
@Setter
public class UpdateTeamMemberRoleRequest {

    @NotNull(message = "目标角色不能为空")
    private TeamRole role;
}
