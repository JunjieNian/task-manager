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
 * 团队活动日志实体，对应 {@code team_activities} 表（Lab3 新增）。
 * <p>
 * 在团队级写操作（成员变动 / 任务变动 / 依赖变动 / Owner 转让 / 解散等）后由
 * {@code ActivityLogService} 写入，供活动 Tab 拉取展示，
 * 设计依据 {@code docs/lab3_dev_plan.md} §3.5。
 */
@Getter
@Setter
@Entity
@Table(
    name = "team_activities",
    indexes = {
        @Index(name = "idx_ta_team_created", columnList = "team_id, created_at")
    }
)
public class TeamActivity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "team_id", nullable = false)
    private Long teamId;

    /** 操作发起人 user_id；解散等场景下原 Owner 也需保留 */
    @Column(name = "actor_id", nullable = false)
    private Long actorId;

    /** 动作语义 key，如 {@code TASK_CREATED} / {@code MEMBER_LEFT} / {@code OWNER_TRANSFERRED} */
    @Column(nullable = false, length = 64)
    private String action;

    /** 目标对象类型，如 {@code TEAM_TASK} / {@code TEAM_MEMBER} / {@code DEPENDENCY} / {@code TEAM} */
    @Column(name = "target_type", nullable = false, length = 32)
    private String targetType;

    /** 目标 ID，可为 null（如解散团队等无单一目标的场景） */
    @Column(name = "target_id")
    private Long targetId;

    /** 附加结构化负载，JSON 字符串，可为 null */
    @Column(name = "payload_json", columnDefinition = "TEXT")
    private String payloadJson;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;
}
