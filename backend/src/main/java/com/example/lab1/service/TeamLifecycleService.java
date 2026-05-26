package com.example.lab1.service;

/**
 * 团队生命周期业务接口（Lab3 新增）。
 * <p>
 * 集中处理「成员主动离开 / Owner 移除成员 / Owner 转让 / 解散团队」四类操作的事务边界。
 * 离开 / 解散过程中的副作用（unassign 任务、级联清理依赖、写活动日志）由本接口实现统一负责。
 * 设计依据见 {@code docs/lab3_dev_plan.md} §3.3 / §3.4。
 */
public interface TeamLifecycleService {

    /**
     * 成员主动离开团队（{@code POST /api/teams/{teamId}/leave}）。
     * <p>
     * Owner 不能走此入口，会抛 {@code OWNER_CANNOT_LEAVE}。
     * 离开时该用户在该团队的全部 {@code team_tasks.assignee_id} 置 NULL。
     */
    void leaveTeam(long teamId, long userId);

    /**
     * Owner 将成员从团队移除（{@code DELETE /api/teams/{teamId}/members/{userId}}）。
     * <p>
     * 与 {@link #leaveTeam} 共享 unassign / 写日志副作用，由 byOwner 区分动作类型。
     */
    void removeMember(long teamId, long ownerId, long targetUserId);

    /**
     * Owner 转让所有权给同团队 Admin。
     * <p>
     * 事务内：原 Owner → ADMIN，目标 ADMIN → OWNER；
     * 目标非 Admin 时抛 {@code TRANSFER_TARGET_NOT_ADMIN}；
     * 目标即调用方自身时抛参数错误。
     */
    void transferOwner(long teamId, long currentOwnerId, long newOwnerUserId);

    /**
     * Owner 解散团队（{@code DELETE /api/teams/{teamId}}）。
     * <p>
     * 物理删除 teams 行，依赖外键 ON DELETE CASCADE 清理 team_members /
     * team_tasks / team_task_dependencies / team_activities。
     * 写活动日志的时机必须在删除之前。
     */
    void dissolveTeam(long teamId, long ownerId);
}
