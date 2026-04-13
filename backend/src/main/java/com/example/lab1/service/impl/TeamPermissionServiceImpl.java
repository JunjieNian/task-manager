package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.TeamPermissionService;

import org.springframework.stereotype.Service;

/**
 * {@link TeamPermissionService} 实现：基于 {@code team_members} 与 {@code team_tasks} 做集中校验。
 * <p>
 * 并行开发说明：成员 B 亦会实现本接口；合并前请与 B 对齐，避免重复逻辑分叉。
 */
@Service
public class TeamPermissionServiceImpl implements TeamPermissionService {

    private final TeamMemberRepository teamMemberRepository;
    private final TeamTaskRepository teamTaskRepository;

    public TeamPermissionServiceImpl(
            TeamMemberRepository teamMemberRepository, TeamTaskRepository teamTaskRepository) {
        this.teamMemberRepository = teamMemberRepository;
        this.teamTaskRepository = teamTaskRepository;
    }

    @Override
    public TeamMember requireMembership(long teamId, long userId) {
        return teamMemberRepository
                .findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(
                        () -> new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));
    }

    @Override
    public TeamMember requireAdmin(long teamId, long userId) {
        TeamMember member = requireMembership(teamId, userId);
        TeamRole role = member.getRole();
        if (role == TeamRole.ADMIN || role == TeamRole.OWNER) {
            return member;
        }
        throw new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限");
    }

    @Override
    public TeamMember requireOwner(long teamId, long userId) {
        TeamMember member = requireMembership(teamId, userId);
        if (member.getRole() == TeamRole.OWNER) {
            return member;
        }
        throw new BusinessException(ErrorCode.REQUIRE_OWNER, "需要团队负责人权限");
    }

    @Override
    public void requireTaskAssignee(long teamId, long taskId, long userId) {
        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));

        Long assigneeId = task.getAssigneeId();
        if (assigneeId == null || !assigneeId.equals(userId)) {
            throw new BusinessException(ErrorCode.NOT_TASK_ASSIGNEE, "只能更新分配给自己的任务状态");
        }
    }
}
