package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TaskOperationLogService;

import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;

/**
 * 团队任务操作日志查询接口（Lab4）。
 * <p>
 * 日志写入由 {@link com.example.lab1.service.impl.TeamTaskServiceImpl} 在创建 / 状态变更等操作中完成；
 * 本 Controller 仅负责鉴权后的只读查询。
 */
@RestController
@Validated
@RequestMapping("/api/teams/{teamId}/tasks/{taskId}/logs")
public class TeamTaskLogController {

    private static final int DEFAULT_LIMIT = 20;

    private final TaskOperationLogService taskOperationLogService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamTaskLogController(
            TaskOperationLogService taskOperationLogService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.taskOperationLogService = taskOperationLogService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    /**
     * GET /api/teams/{teamId}/tasks/{taskId}/logs
     */
    @GetMapping
    public Result<ArrayList<TaskLogVO>> list(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId,
            @RequestParam(defaultValue = "" + DEFAULT_LIMIT) int limit) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(new ArrayList<>(
                taskOperationLogService.listTeamTaskLogs(userId, teamId, taskId, limit)));
    }
}
