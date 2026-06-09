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
 * 团队任务操作日志实体，对应 {@code team_task_logs} 表（Lab4 新增）。
 * <p>
 * 通过 {@code team_id + task_id} 组合进行权限过滤与时间倒序查询。
 */
@Getter
@Setter
@Entity
@Table(
    name = "team_task_logs",
    indexes = {
        @Index(name = "idx_ttl_team_task_created", columnList = "team_id, task_id, created_at"),
        @Index(name = "idx_ttl_team_created", columnList = "team_id, created_at")
    }
)
public class TeamTaskLog {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "task_id", nullable = false)
    private Long taskId;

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
