package com.example.lab1.service;

import com.example.lab1.dto.NotificationVO;

import java.util.List;

/**
 * 站内通知业务接口（Lab4 新增）。
 * <p>
 * 写入入口由具体业务 Service 调用（当前为成员离队/被移除）；读取入口供顶栏通知栏拉取。
 * 操作人/收件人均以后端认证上下文与团队成员关系为准，不信任前端传入的用户 ID。
 */
public interface NotificationService {

    /**
     * 成员离队 / 被移除后，给该团队的 Owner 与全部 Admin（排除离队者本人）各写一条提醒，
     * 提示重新分配被释放的任务。
     *
     * @param teamId            团队 ID
     * @param leftUserId        离队 / 被移除的成员 user_id
     * @param leftUserName      离队成员用户名快照
     * @param removedByOwner    {@code true} 为被 Owner 移除，{@code false} 为主动离开
     * @param unassignedCount   被置为未分配的（未完成）任务数
     * @param retainedDoneCount 保留历史负责人的已完成任务数
     */
    void notifyManagersOnMemberLeave(
            long teamId,
            long leftUserId,
            String leftUserName,
            boolean removedByOwner,
            int unassignedCount,
            int retainedDoneCount);

    /** 拉取某用户的通知，按时间倒序分页；{@code unreadOnly} 为真时只取未读。 */
    List<NotificationVO> listForUser(long userId, boolean unreadOnly, int limit);

    /** 统计某用户的未读通知数。 */
    long countUnread(long userId);

    /** 将某条通知标记为已读；仅收件人本人可操作，否则视为不存在。 */
    void markRead(long userId, long notificationId);

    /** 将某用户的全部未读通知标记为已读。 */
    void markAllRead(long userId);
}
