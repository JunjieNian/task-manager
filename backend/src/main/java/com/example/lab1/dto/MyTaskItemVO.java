package com.example.lab1.dto;

import com.example.lab1.entity.TeamTask;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 「我的任务」聚合视图中的单条条目，包含来源团队信息。
 * <p>
 * {@code teamName} 需由 Service 层额外查询后填充。
 */
@Getter
@Setter
public class MyTaskItemVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long taskId;
    private Long teamId;

    /** 由 Service 层补全 */
    private String teamName;

    private String title;
    private TeamTask.Status status;
    private TeamTask.Priority priority;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime dueAt;
}
