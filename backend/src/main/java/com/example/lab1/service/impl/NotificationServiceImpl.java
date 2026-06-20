package com.example.lab1.service.impl;

import com.example.lab1.dto.NotificationVO;
import com.example.lab1.entity.Notification;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.common.ErrorCode;
import com.example.lab1.repository.NotificationRepository;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.service.NotificationService;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * {@link NotificationService} 的实现。
 * <p>
 * 写入镜像 {@code ActivityLogServiceImpl} 的构造注入风格；读取按收件人过滤，
 * 标记已读前校验通知归属，避免越权读取/篡改他人通知。
 */
@Service
public class NotificationServiceImpl implements NotificationService {

    /** 通知类型：成员离队后提示重新分配任务。 */
    public static final String TYPE_MEMBER_LEFT_REASSIGN = "MEMBER_LEFT_REASSIGN";

    private static final int MAX_LIMIT = 100;

    private final NotificationRepository notificationRepository;
    private final TeamMemberRepository teamMemberRepository;

    public NotificationServiceImpl(
            NotificationRepository notificationRepository,
            TeamMemberRepository teamMemberRepository) {
        this.notificationRepository = notificationRepository;
        this.teamMemberRepository = teamMemberRepository;
    }

    @Override
    @Transactional
    public void notifyManagersOnMemberLeave(
            long teamId,
            long leftUserId,
            String leftUserName,
            boolean removedByOwner,
            int unassignedCount,
            int retainedDoneCount) {
        String message = buildMemberLeaveMessage(
                leftUserName, removedByOwner, unassignedCount, retainedDoneCount);
        String payload = buildMemberLeavePayload(
                leftUserId, leftUserName, removedByOwner, unassignedCount, retainedDoneCount);

        for (TeamMember member : teamMemberRepository.findByTeamId(teamId)) {
            boolean isManager =
                    member.getRole() == TeamRole.OWNER || member.getRole() == TeamRole.ADMIN;
            if (!isManager || member.getUserId() == leftUserId) {
                continue;
            }
            Notification notification = new Notification();
            notification.setRecipientUserId(member.getUserId());
            notification.setTeamId(teamId);
            notification.setType(TYPE_MEMBER_LEFT_REASSIGN);
            notification.setMessage(message);
            notification.setPayloadJson(payload);
            notificationRepository.save(notification);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public List<NotificationVO> listForUser(long userId, boolean unreadOnly, int limit) {
        int safeLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
        PageRequest page = PageRequest.of(0, safeLimit);
        List<Notification> rows =
                unreadOnly
                        ? notificationRepository
                                .findByRecipientUserIdAndReadFalseOrderByCreatedAtDescIdDesc(
                                        userId, page)
                        : notificationRepository
                                .findByRecipientUserIdOrderByCreatedAtDescIdDesc(userId, page);
        return rows.stream().map(NotificationVO::fromEntity).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public long countUnread(long userId) {
        return notificationRepository.countByRecipientUserIdAndReadFalse(userId);
    }

    @Override
    @Transactional
    public void markRead(long userId, long notificationId) {
        Notification notification =
                notificationRepository
                        .findById(notificationId)
                        // 非收件人不应感知通知是否存在，统一按"不存在"处理，避免越权探测
                        .filter(n -> n.getRecipientUserId() != null
                                && n.getRecipientUserId() == userId)
                        .orElseThrow(
                                () -> new BusinessException(ErrorCode.NOT_FOUND, "通知不存在"));
        if (!notification.isRead()) {
            notification.setRead(true);
            notificationRepository.save(notification);
        }
    }

    @Override
    @Transactional
    public void markAllRead(long userId) {
        notificationRepository.markAllReadByRecipient(userId);
    }

    private static String buildMemberLeaveMessage(
            String leftUserName, boolean removedByOwner, int unassignedCount, int retainedDoneCount) {
        String action = removedByOwner ? "已被移出团队" : "已离开团队";
        StringBuilder sb = new StringBuilder();
        sb.append("成员 ").append(leftUserName).append(' ').append(action).append('。');
        if (unassignedCount > 0) {
            sb.append("其 ").append(unassignedCount)
                    .append(" 个未完成任务已置为未分配，请重新分配。");
        }
        if (retainedDoneCount > 0) {
            sb.append("另有 ").append(retainedDoneCount)
                    .append(" 个已完成任务保留其历史负责人。");
        }
        return sb.toString();
    }

    private static String buildMemberLeavePayload(
            long leftUserId,
            String leftUserName,
            boolean removedByOwner,
            int unassignedCount,
            int retainedDoneCount) {
        return "{\"leftUserId\":" + leftUserId
                + ",\"leftUserName\":" + jsonValue(leftUserName)
                + ",\"removedByOwner\":" + removedByOwner
                + ",\"unassignedCount\":" + unassignedCount
                + ",\"retainedDoneCount\":" + retainedDoneCount
                + "}";
    }

    private static String jsonValue(String value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }
}
