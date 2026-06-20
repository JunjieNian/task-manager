package com.example.lab1.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;

import lombok.Getter;
import lombok.Setter;

import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 站内通知实体，对应 {@code notifications} 表（Lab4 新增）。
 * <p>
 * 与团队活动日志（{@code team_activities}，团队范围、全员可见）不同，
 * 通知是<strong>面向单个收件人</strong>的提醒，带未读状态，供顶栏通知栏拉取。
 * 目前由 {@code TeamLifecycleServiceImpl} 在成员离队/被移除时给 Owner+Admin 写入，
 * 提示重新分配任务；后续可扩展其它通知类型。
 */
@Getter
@Setter
@Entity
@Table(
    name = "notifications",
    indexes = {
        @Index(name = "idx_notif_recipient_read_created",
               columnList = "recipient_user_id, is_read, created_at")
    }
)
public class Notification {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 收件人 user_id */
    @Column(name = "recipient_user_id", nullable = false)
    private Long recipientUserId;

    /** 关联团队，可为 null（非团队类通知） */
    @Column(name = "team_id")
    private Long teamId;

    /** 通知类型语义 key，如 {@code MEMBER_LEFT_REASSIGN} */
    @Column(nullable = false, length = 64)
    private String type;

    /** 面向用户的可读提示文案 */
    @Column(nullable = false, length = 500)
    private String message;

    /** 附加结构化负载，JSON 字符串，可为 null */
    @Column(name = "payload_json", columnDefinition = "TEXT")
    private String payloadJson;

    /** 是否已读，默认未读 */
    @Column(name = "is_read", nullable = false)
    private boolean read = false;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
