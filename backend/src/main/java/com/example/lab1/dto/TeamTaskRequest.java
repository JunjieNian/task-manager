package com.example.lab1.dto;

import com.example.lab1.entity.TeamTask;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * Admin/Owner 创建或完整更新团队任务的请求体。
 * <p>
 * 与 {@link UpdateTeamTaskStatusRequest} 完全分开：
 * Admin 走本接口做完整写入，Member 只走状态更新入口。
 */
@Getter
@Setter
public class TeamTaskRequest {

    @NotBlank(message = "任务标题不能为空")
    @Size(max = 100, message = "标题不能超过 100 字符")
    private String title;

    @Size(max = 2000, message = "描述不能超过 2000 字符")
    private String description;

    @NotNull(message = "任务状态不能为空")
    private TeamTask.Status status;

    @NotNull(message = "任务优先级不能为空")
    private TeamTask.Priority priority;

    @NotNull(message = "截止时间不能为空")
    private LocalDateTime dueAt;

    /** 可选：指派负责人用户 ID，为 null 表示不指派 */
    private Long assigneeId;
}
