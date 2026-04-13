package com.example.lab1.entity;

import jakarta.persistence.*;

import lombok.Getter;
import lombok.Setter;

import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.UpdateTimestamp;

import java.time.LocalDateTime;

/**
 * 任务实体，对应 {@code tasks} 表（见 {@code docs/database.md} 第 4 节）。
 * <p>
 * {@code user_id} 用于与 {@code users} 关联，是实现多租户任务隔离的外键；
 * 状态与优先级以字符串形式落库，与文档中的 {@code ENUM} 定义一致。
 */
@Getter
@Setter
@Entity
@Table(
    name = "tasks",
    indexes = {
        @Index(name = "idx_tasks_user_id", columnList = "user_id"),
        @Index(name = "idx_tasks_user_status_priority", columnList = "user_id, status, priority")
    }
)
public class Task {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 100)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Status status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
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
     * 任务状态，取值须与数据库 {@code status} 列一致。
     */
    public enum Status {
        /** 待处理 */
        TODO,
        /** 进行中 */
        IN_PROGRESS,
        /** 已完成 */
        DONE
    }

    /**
     * 任务优先级，取值须与数据库 {@code priority} 列一致。
     */
    public enum Priority {
        /** 低 */
        LOW,
        /** 中 */
        MEDIUM,
        /** 高 */
        HIGH
    }
}
