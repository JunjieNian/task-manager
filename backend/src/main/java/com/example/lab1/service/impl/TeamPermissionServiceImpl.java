package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.TeamPermissionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * {@link TeamPermissionService} 实现——集中进行团队成员与任务权限校验。
 *
 * <p>所有校验方法均采用“不满足即抛 {@link BusinessException}”的模式，
 * 成功时返回相关实体供调用方继续使用，避免重复查询数据库。</p>
 *
 * <ul>
 *   <li>{@link #requireMembership(long, long)}  —— 是否为团队成员</li>
 *   <li>{@link #requireAdmin(long, long)}       —— 是否为管理员或拥有者</li>
 *   <li>{@link #requireOwner(long, long)}       —— 是否为拥有者</li>
 *   <li>{@link #requireTaskAssignee(long, long, long)} —— 是否为任务负责人</li>
 * </ul>
 */
@Service
public class TeamPermissionServiceImpl implements TeamPermissionService {

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private TeamTaskRepository teamTaskRepository;

    /**
     * 校验用户是否为团队成员。
     *
     * @param teamId 团队 ID
     * @param userId 用户 ID
     * @return 团队成员关系实体（包含角色信息）
     * @throws BusinessException {@link ErrorCode#NOT_TEAM_MEMBER} 若非成员
     */
    @Override
    public TeamMember requireMembership(long teamId, long userId) {
        return teamMemberRepository.findByTeamIdAndUserId(teamId, userId)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.NOT_TEAM_MEMBER,
                        "您不是该团队成员"));
    }

    /**
     * 校验用户是否拥有 Admin 或 Owner 角色。
     *
     * @param teamId 团队 ID
     * @param userId 用户 ID
     * @return 团队成员关系实体
     * @throws BusinessException {@link ErrorCode#NOT_TEAM_MEMBER} 若非成员
     * @throws BusinessException {@link ErrorCode#REQUIRE_ADMIN} 若非 Admin/Owner
     */
    @Override
    public TeamMember requireAdmin(long teamId, long userId) {
        TeamMember member = requireMembership(teamId, userId);
        if (member.getRole() != TeamRole.OWNER && member.getRole() != TeamRole.ADMIN) {
            throw new BusinessException(
                    ErrorCode.REQUIRE_ADMIN,
                    "需要管理员或拥有者权限");
        }
        return member;
    }

    /**
     * 校验用户是否拥有 Owner 角色（团队创建者）。
     *
     * @param teamId 团队 ID
     * @param userId 用户 ID
     * @return 团队成员关系实体
     * @throws BusinessException {@link ErrorCode#NOT_TEAM_MEMBER} 若非成员
     * @throws BusinessException {@link ErrorCode#REQUIRE_OWNER} 若非 Owner
     */
    @Override
    public TeamMember requireOwner(long teamId, long userId) {
        TeamMember member = requireMembership(teamId, userId);
        if (member.getRole() != TeamRole.OWNER) {
            throw new BusinessException(
                    ErrorCode.REQUIRE_OWNER,
                    "需要拥有者权限");
        }
        return member;
    }

    /**
     * 校验指定团队任务是否已分配给当前用户。
     *
     * <p>如任务不存在或不属于该团队，视为校验失败。</p>
     *
     * @param teamId 团队 ID
     * @param taskId 任务 ID
     * @param userId 用户 ID
     * @throws BusinessException {@link ErrorCode#TEAM_TASK_NOT_FOUND} 任务不存在
     * @throws BusinessException {@link ErrorCode#NOT_TASK_ASSIGNEE} 任务未分配给该用户
     */
    @Override
    public void requireTaskAssignee(long teamId, long taskId, long userId) {
        TeamTask task = teamTaskRepository.findByIdAndTeamId(taskId, teamId)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.TEAM_TASK_NOT_FOUND,
                        "团队任务不存在"));
        if (task.getAssigneeId() == null || !task.getAssigneeId().equals(userId)) {
            throw new BusinessException(
                    ErrorCode.NOT_TASK_ASSIGNEE,
                    "任务未分配给您，无权修改状态");
        }
    }
}