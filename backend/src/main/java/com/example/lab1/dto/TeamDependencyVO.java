package com.example.lab1.dto;

import com.fasterxml.jackson.annotation.JsonFormat;

import lombok.Getter;
import lombok.Setter;

import java.io.Serializable;
import java.time.LocalDateTime;

/**
 * 团队任务依赖视图对象。
 * <p>
 * 由 {@code TeamTaskDependencyService.listDependencies} 返回，前端用于「前置 / 后继」面板展示。
 */
@Getter
@Setter
public class TeamDependencyVO implements Serializable {

    private static final long serialVersionUID = 1L;

    private Long id;

    private Long teamId;

    /** 后继任务 ID */
    private Long taskId;

    /** 前置任务 ID */
    private Long dependsOnTaskId;

    /** 前置任务标题（由 Service 层补全） */
    private String dependsOnTitle;

    /** 前置任务状态（DONE 时前端不再展示阻塞徽标） */
    private String dependsOnStatus;

    @JsonFormat(pattern = "yyyy-MM-dd HH:mm:ss")
    private LocalDateTime createdAt;
}
