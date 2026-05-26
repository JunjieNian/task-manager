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
 * 个人任务依赖实体，对应 {@code personal_task_dependencies} 表（Lab3 新增）。
 * <p>
 * 表示「{@code task_id} 依赖 {@code dependsOnTaskId}」的有向边，
 * 与 Lab2 团队任务依赖 {@link TeamTaskDependency} 在同一系统中并存但完全隔离，
 * 设计依据见 {@code docs/lab3_dev_plan.md} §3.1。
 */
@Getter
@Setter
@Entity
@Table(
    name = "personal_task_dependencies",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_ptd_pair", columnNames = {"task_id", "depends_on_task_id"})
    },
    indexes = {
        @Index(name = "idx_ptd_task",    columnList = "task_id"),
        @Index(name = "idx_ptd_depends", columnList = "depends_on_task_id")
    }
)
public class PersonalTaskDependency {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** 后继任务（依赖方）ID，引用 {@link Task#getId()} */
    @Column(name = "task_id", nullable = false)
    private Long taskId;

    /** 前置任务（被依赖方）ID，引用 {@link Task#getId()} */
    @Column(name = "depends_on_task_id", nullable = false)
    private Long dependsOnTaskId;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
