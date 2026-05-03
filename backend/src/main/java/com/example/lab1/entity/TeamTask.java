package com.example.lab1.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 团队任务实体，对应 {@code team_tasks} 表。
 * <p>
 * 与 Lab1 的个人任务表（{@code tasks}）完全隔离，
 * 原因见 {@code docs/lab2_dev_plan.md} §3.3。
 */
@Getter
@Setter
@Entity
@Table(
    name = "team_tasks",
    indexes = {
        @Index(name = "idx_team_tasks_team_id",    columnList = "team_id"),
        @Index(name = "idx_team_tasks_assignee_id", columnList = "assignee_id")
    }
)
public class TeamTask {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    @Column(name = "creator_id", nullable = false)
    private Long creatorId;

    /** 可为空：未指派状态 */
    @Column(name = "assignee_id")
    private Long assigneeId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Priority priority;

    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /**
     * 团队任务状态，取值须与数据库 {@code status} 列一致。
     */
    public enum Status {
        TODO, IN_PROGRESS, DONE
    }

    /**
     * 团队任务优先级，取值须与数据库 {@code priority} 列一致。
     */
    public enum Priority {
        LOW, MEDIUM, HIGH
    }
}
