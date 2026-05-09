package com.example.lab1.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import lombok.Getter;
import lombok.Setter;

import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

/**
 * 团队任务依赖实体，对应 {@code team_task_dependencies} 表（Lab3 新增）。
 * <p>
 * 表示「在 {@code teamId} 团队下 {@code taskId} 依赖 {@code dependsOnTaskId}」。
 * 跨团队依赖将由 Service 层用 {@code teamId} 校验拒绝，详见 {@code docs/lab3_dev_plan.md} §3.1。
 */
@Getter
@Setter
@Entity
@Table(
    name = "team_task_dependencies",
    uniqueConstraints = {
        @UniqueConstraint(
            name = "uk_ttd_triplet",
            columnNames = {"team_id", "task_id", "depends_on_task_id"})
    },
    indexes = {
        @Index(name = "idx_ttd_team_task", columnList = "team_id, task_id")
    }
)
public class TeamTaskDependency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 团队 ID，引用 {@link Team#getId()} */
    @Column(name = "team_id", nullable = false)
    private Long teamId;

    /** 后继任务（依赖方）ID，引用 {@link TeamTask#getId()} */
    @Column(name = "task_id", nullable = false)
    private Long taskId;

    /** 前置任务（被依赖方）ID，引用 {@link TeamTask#getId()} */
    @Column(name = "depends_on_task_id", nullable = false)
    private Long dependsOnTaskId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
