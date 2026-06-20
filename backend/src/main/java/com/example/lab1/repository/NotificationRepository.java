package com.example.lab1.repository;

import com.example.lab1.entity.Notification;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 站内通知持久化接口，对应 {@code notifications} 表（Lab4 新增）。
 */
@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    /** 按收件人拉取全部通知，最新在前，分页由调用方控制。 */
    List<Notification> findByRecipientUserIdOrderByCreatedAtDescIdDesc(
            Long recipientUserId, Pageable pageable);

    /** 按收件人拉取未读通知，最新在前。 */
    List<Notification> findByRecipientUserIdAndReadFalseOrderByCreatedAtDescIdDesc(
            Long recipientUserId, Pageable pageable);

    /** 统计某收件人的未读通知数。 */
    long countByRecipientUserIdAndReadFalse(Long recipientUserId);

    /** 将某收件人的全部未读通知标记为已读。 */
    @Modifying
    @Query("update Notification n set n.read = true "
            + "where n.recipientUserId = :recipientUserId and n.read = false")
    int markAllReadByRecipient(@Param("recipientUserId") Long recipientUserId);
}
