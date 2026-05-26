package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamActivityRepository;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TeamLifecycleService;
import com.example.lab1.service.TeamPermissionService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * {@link TeamLifecycleService} 的实现。
 * <p>
 * 负责成员离开、Owner 移除成员、Owner 转让、团队解散四类生命周期操作，
 * 同时处理关联任务 unassign、成员记录清理、活动日志写入等副作用。
 * 所有方法均开启 {@link Transactional}，保证原子性。
 */
@Service
@Transactional
public class TeamLifecycleServiceImpl implements TeamLifecycleService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamTaskRepository teamTaskRepository;
    private final TeamTaskDependencyRepository teamTaskDependencyRepository;
    private final TeamActivityRepository teamActivityRepository;
    private final TeamPermissionService teamPermissionService;
    private final ActivityLogService activityLogService;

    public TeamLifecycleServiceImpl(
            TeamRepository teamRepository,
            TeamMemberRepository teamMemberRepository,
            TeamTaskRepository teamTaskRepository,
            TeamTaskDependencyRepository teamTaskDependencyRepository,
            TeamActivityRepository teamActivityRepository,
            TeamPermissionService teamPermissionService,
            ActivityLogService activityLogService) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamTaskRepository = teamTaskRepository;
        this.teamTaskDependencyRepository = teamTaskDependencyRepository;
        this.teamActivityRepository = teamActivityRepository;
        this.teamPermissionService = teamPermissionService;
        this.activityLogService = activityLogService;
    }

    @Override
    public void leaveTeam(long teamId, long userId) {
        // 1. 校验成员身份，获取成员记录
        TeamMember member = teamPermissionService.requireMembership(teamId, userId);

        // 2. Owner 不允许直接离开
        if (member.getRole() == TeamRole.OWNER) {
            throw new BusinessException(ErrorCode.OWNER_CANNOT_LEAVE,
                    "Owner cannot leave team directly. Transfer ownership or dissolve the team first.");
        }

        // 3. 将该成员在此团队的任务全部 unassign
        unassignUserTasks(teamId, userId);

        // 4. 删除成员关系
        teamMemberRepository.delete(member);

        // 5. 记录活动日志
        activityLogService.record(teamId, userId, "MEMBER_LEFT", "MEMBER", userId, null);
    }

    @Override
    public void removeMember(long teamId, long ownerId, long targetUserId) {
        // 1. 校验调用者是 Owner
        teamPermissionService.requireOwner(teamId, ownerId);

        // 2. 校验目标成员存在，不能是 Owner（防御性检查）
        TeamMember targetMember = teamPermissionService.requireMembership(teamId, targetUserId);
        if (targetMember.getRole() == TeamRole.OWNER) {
            throw new BusinessException(ErrorCode.OWNER_CANNOT_LEAVE,
                    "Cannot remove the owner through this interface. Use transfer or dissolve instead.");
        }

        // 3. 将被移除成员的任务 unassign
        unassignUserTasks(teamId, targetUserId);

        // 4. 删除成员关系
        teamMemberRepository.delete(targetMember);

        // 5. 记录活动日志
        activityLogService.record(teamId, ownerId, "MEMBER_REMOVED", "MEMBER", targetUserId, null);
    }

    @Override
    public void transferOwner(long teamId, long currentOwnerId, long newOwnerUserId) {
        // 1. 校验当前调用者是 Owner，并获取其成员记录
        TeamMember currentOwnerMember = teamPermissionService.requireOwner(teamId, currentOwnerId);

        // 2. 防御：不能转让给自己
        if (currentOwnerId == newOwnerUserId) {
            throw new BusinessException(ErrorCode.PARAM_ERROR,
                    "Cannot transfer ownership to yourself.");
        }

        // 3. 查找目标成员，必须是该团队 Admin
        TeamMember targetMember = teamMemberRepository.findByTeamIdAndUserId(teamId, newOwnerUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_TEAM_MEMBER,
                        "Target user is not a member of this team."));
        if (targetMember.getRole() != TeamRole.ADMIN) {
            throw new BusinessException(ErrorCode.TRANSFER_TARGET_NOT_ADMIN,
                    "Transfer target must be an Admin of the team.");
        }

        // 4. 角色互换：原 Owner → Admin，目标 Admin → Owner
        currentOwnerMember.setRole(TeamRole.ADMIN);
        targetMember.setRole(TeamRole.OWNER);
        teamMemberRepository.save(currentOwnerMember);
        teamMemberRepository.save(targetMember);

        // 5. 记录活动日志
        activityLogService.record(teamId, currentOwnerId, "OWNER_TRANSFERRED", "TEAM", teamId,
                "{\"newOwnerId\":" + newOwnerUserId + "}");
    }

    @Override
    public void dissolveTeam(long teamId, long ownerId) {
        // 1. 校验调用者是 Owner
        teamPermissionService.requireOwner(teamId, ownerId);

        // 2. 按依赖顺序显式清理关联数据（JPA ddl-auto 不会生成 FK CASCADE）
        //    顺序：依赖边 → 活动日志 → 任务 → 成员 → 团队
        teamTaskDependencyRepository.deleteAllByTeamId(teamId);
        teamActivityRepository.deleteAllByTeamId(teamId);
        teamTaskRepository.deleteAllByTeamId(teamId);
        teamMemberRepository.deleteAllByTeamId(teamId);

        // 3. 物理删除团队
        teamRepository.deleteById(teamId);
    }

    // ----------------------------------------------------------------
    // 私有辅助方法
    // ----------------------------------------------------------------

    /**
     * 将指定用户在指定团队中的全部任务取消分配（assignee_id = NULL）。
     * 使用遍历方式更新，确保 JPA 自动跟踪变更，在事务提交时执行 UPDATE。
     */
    private void unassignUserTasks(long teamId, long userId) {
        List<TeamTask> tasks = teamTaskRepository.findByTeamId(teamId);
        for (TeamTask task : tasks) {
            if (task.getAssigneeId() != null && task.getAssigneeId().equals(userId)) {
                task.setAssigneeId(null);
                teamTaskRepository.save(task); // 显式保存（可选，@Transactional 内 dirty checking 也会生效）
            }
        }
    }
}