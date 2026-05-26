package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamTaskService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/**
 * 团队任务接口。
 *
 * <pre>
 * GET    /api/teams/{teamId}/tasks                  — 任务列表（所有成员可读）
 * GET    /api/teams/{teamId}/tasks/{taskId}         — 任务详情（所有成员可读）
 * POST   /api/teams/{teamId}/tasks                  — 创建任务（Admin/Owner）
 * PUT    /api/teams/{teamId}/tasks/{taskId}         — 完整更新任务（Admin/Owner）
 * PATCH  /api/teams/{teamId}/tasks/{taskId}/status  — 仅更新状态（Member 更新自己负责的任务）
 * DELETE /api/teams/{teamId}/tasks/{taskId}         — 删除任务（Admin/Owner）
 * </pre>
 *
 * <p>注意：PATCH status 与 PUT 是两个独立入口，不合并处理。
 */
@RestController
@Validated
@RequestMapping("/api/teams/{teamId}/tasks")
public class TeamTaskController {

    private final TeamTaskService teamTaskService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamTaskController(TeamTaskService teamTaskService, CurrentUserIdProvider currentUserIdProvider) {
        this.teamTaskService = teamTaskService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    /** GET /api/teams/{teamId}/tasks */
    @GetMapping
    public Result<ArrayList<TeamTaskVO>> list(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(new ArrayList<>(teamTaskService.listTasks(userId, teamId)));
    }

    /** GET /api/teams/{teamId}/tasks/{taskId} */
    @GetMapping("/{taskId}")
    public Result<TeamTaskVO> getById(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(teamTaskService.getTask(userId, teamId, taskId));
    }

    /** POST /api/teams/{teamId}/tasks */
    @PostMapping
    public Result<LinkedHashMap<String, Long>> create(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @Valid @RequestBody TeamTaskRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        long newId = teamTaskService.createTask(userId, teamId, request);
        LinkedHashMap<String, Long> data = new LinkedHashMap<>();
        data.put("id", newId);
        return Result.success("创建成功", data);
    }

    /** PUT /api/teams/{teamId}/tasks/{taskId} */
    @PutMapping("/{taskId}")
    public Result<Serializable> update(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId,
            @Valid @RequestBody TeamTaskRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        teamTaskService.updateTask(userId, teamId, taskId, request);
        return Result.successWithoutData("更新成功");
    }

    /** PATCH /api/teams/{teamId}/tasks/{taskId}/status */
    @PatchMapping("/{taskId}/status")
    public Result<Serializable> patchStatus(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId,
            @Valid @RequestBody UpdateTeamTaskStatusRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        teamTaskService.patchStatus(userId, teamId, taskId, request);
        return Result.successWithoutData("状态更新成功");
    }

    /** DELETE /api/teams/{teamId}/tasks/{taskId} */
    @DeleteMapping("/{taskId}")
    public Result<Serializable> delete(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId) {
        long userId = currentUserIdProvider.currentUserId();
        teamTaskService.deleteTask(userId, teamId, taskId);
        return Result.successWithoutData("删除成功");
    }
}
