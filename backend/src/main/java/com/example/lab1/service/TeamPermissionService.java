package com.example.lab1.service;

import com.example.lab1.entity.TeamMember;

/**
 * 团队权限校验服务，集中管理权限判断逻辑，供各 Service 复用。
 * <p>
 * 校验失败时统一抛出 {@link com.example.lab1.exception.BusinessException}，
 * 不在 Controller 层散落权限判断。
 */
public interface TeamPermissionService {

    /**
     * 校验用户是否属于该团队，返回成员记录；不是则抛 403。
     *
     * @param teamId 团队主键
     * @param userId 当前用户主键
     * @return 成员记录，非 {@code null}
     */
    TeamMember requireMembership(long teamId, long userId);

    /**
     * 校验用户是否是 Admin 或 Owner；不是则抛 403。
     */
    TeamMember requireAdmin(long teamId, long userId);

    /**
     * 校验用户是否是 Owner；不是则抛 403。
     */
    TeamMember requireOwner(long teamId, long userId);

    /**
     * 校验指定任务是否分配给该用户；不是则抛 403。
     */
    void requireTaskAssignee(long teamId, long taskId, long userId);
}
