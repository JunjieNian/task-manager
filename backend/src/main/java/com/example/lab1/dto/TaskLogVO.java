package com.example.lab1.dto;

import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * Lab4 任务操作日志视图对象。
 * <p>
 * 同时用于个人任务与团队任务日志接口的返回。
 */
@Getter
@Setter
public class TaskLogVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;
    private Long taskId;
    private Long teamId;
    private Long actorId;
    private String actorName;
    private TaskLogAction action;
    private TaskLogTargetType targetType;
    private String summary;
    private String detailJson;
    private String taskTitleSnapshot;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
