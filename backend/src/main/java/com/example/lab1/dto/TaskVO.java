package com.example.lab1.dto;

import com.example.lab1.entity.Task;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 返回给前端的任务视图，对应 api.md §4.2，不包含 {@code userId}。
 */
@Getter
@Setter
public class TaskVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private String title;
    private String description;
    private Task.Status status;
    private Task.Priority priority;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime updatedAt;

    /**
     * 从实体转换为对外 VO，屏蔽内部字段。
     *
     * @param entity 持久化实体，非 {@code null}
     * @return 视图对象
     */
    public static TaskVO fromEntity(Task entity) {
        TaskVO vo = new TaskVO();
        vo.setId(entity.getId());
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
