package com.example.lab1.dto;

import com.example.lab1.entity.TeamTask;

import jakarta.validation.constraints.NotNull;

import lombok.Getter;
import lombok.Setter;

/**
 * Member 更新自己负责任务状态的请求体。
 * <p>
 * 与 {@link TeamTaskRequest} 完全分开：
 * Member 只能修改状态，不能触碰标题、描述、优先级、负责人等字段。
 */
@Getter
@Setter
public class UpdateTeamTaskStatusRequest {

    @NotNull(message = "任务状态不能为空")
    private TeamTask.Status status;
}
