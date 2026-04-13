package com.example.lab1.dto;

import com.example.lab1.entity.TeamTask;
import com.fasterxml.jackson.annotation.JsonFormat;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 团队任务视图，返回给前端。
 */
@Getter
@Setter
public class TeamTaskVO {

    private Long id;
    private Long teamId;
    private Long creatorId;
    private Long assigneeId;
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
