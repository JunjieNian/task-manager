package com.example.lab1.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 团队活动日志视图对象。
 * <p>
 * 由 {@code GET /api/teams/{teamId}/activities} 返回，
 * 字段命名与 {@link com.example.lab1.entity.TeamActivity} 一一对应。
 */
@Getter
@Setter
public class TeamActivityVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long teamId;

    private Long actorId;

    /** 操作发起人用户名（由 Service 层补全） */
    private String actorName;

    /** 动作语义 key，如 {@code TASK_CREATED} */
    private String action;

    /** 目标对象类型，如 {@code TEAM_TASK} */
    private String targetType;

    /** 目标 ID，可为 null */
    private Long targetId;

    /** 附加结构化负载，原样透传给前端 */
    private String payloadJson;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
