package com.example.lab1.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
 * 个人任务操作日志实体，对应 {@code personal_task_logs} 表（Lab4 新增）。
 * <p>
 * 为满足“删除任务后仍可追溯”的要求，本表不对 {@code tasks} 建级联外键。
 */
@Getter
@Setter
@Entity
@Table(
    name = "personal_task_logs",
    indexes = {
        @Index(name = "idx_ptl_task_created", columnList = "task_id, created_at"),
        @Index(name = "idx_ptl_owner_created", columnList = "owner_user_id, created_at")
    }
)
public class PersonalTaskLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

    @Column(name = "owner_user_id", nullable = false)
    private Long ownerUserId;

    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    @Column(name = "actor_name_snapshot", nullable = false, length = 100)
    private String actorNameSnapshot;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 64)
    private TaskLogAction action;

    @Enumerated(EnumType.STRING)
    @Column(name = "target_type", nullable = false, length = 32)
    private TaskLogTargetType targetType;

    @Column(nullable = false, length = 255)
    private String summary;

    @Column(name = "detail_json", columnDefinition = "TEXT")
    private String detailJson;

    @Column(name = "task_title_snapshot", length = 100)
    private String taskTitleSnapshot;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
