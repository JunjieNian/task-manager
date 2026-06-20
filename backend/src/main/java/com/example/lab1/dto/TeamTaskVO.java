package com.example.lab1.dto;

import com.example.lab1.entity.TeamTask;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 团队任务视图，返回给前端。
 */
@Getter
@Setter
public class TeamTaskVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long teamId;
    private Long creatorId;
    private Long assigneeId;
    /** 创建人用户名；未解析到则为 {@code null} */
    private String creatorName;
    /** 负责人用户名；未指派或未解析到则为 {@code null} */
    private String assigneeName;
    /** 负责人是否已离队：已指派但不再是当前团队成员（如已完成任务保留的历史负责人）时为 {@code true} */
    private boolean assigneeLeftTeam;
    private String title;
    private String description;
    private TeamTask.Status status;
    private TeamTask.Priority priority;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;

    /**
     * 从实体转换为视图对象。
     */
    public static TeamTaskVO fromEntity(TeamTask entity) {
        TeamTaskVO vo = new TeamTaskVO();
        vo.setId(entity.getId());
        vo.setTeamId(entity.getTeamId());
        vo.setCreatorId(entity.getCreatorId());
        vo.setAssigneeId(entity.getAssigneeId());
        vo.setCreatorName(null);
        vo.setAssigneeName(null);
        vo.setTitle(entity.getTitle());
        vo.setDescription(entity.getDescription());
        vo.setStatus(entity.getStatus());
        vo.setPriority(entity.getPriority());
        vo.setDueAt(entity.getDueAt());
        vo.setCreatedAt(entity.getCreatedAt());
        vo.setUpdatedAt(entity.getUpdatedAt());
        return vo;
    }
}
