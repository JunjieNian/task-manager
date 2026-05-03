package com.example.lab1.dto;

import com.example.lab1.entity.Task;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;

/**
 * 创建与更新任务的请求体，对应 api.md §6.3 / §6.4。
 * <p>
 * 不包含 {@code userId}，由服务端根据当前登录用户写入。
 */
@Getter
@Setter
public class TaskRequest {

    @NotBlank(message = "任务标题不能为空")
    @Size(max = 100, message = "标题长度不能超过 100 字符")
    private String title;

    @Size(max = 2000, message = "描述最长不能超过 2000 字符")
    private String description;

    @NotNull(message = "任务状态不能为空")
    private Task.Status status;

    @NotNull(message = "任务优先级不能为空")
    private Task.Priority priority;

    @NotNull(message = "截止时间不能为空")
    private LocalDateTime dueAt;
}
