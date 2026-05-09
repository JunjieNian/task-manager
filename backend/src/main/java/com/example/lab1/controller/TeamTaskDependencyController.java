package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.AddDependencyRequest;
import com.example.lab1.dto.TeamDependencyVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamTaskDependencyService;

import jakarta.validation.Valid;

import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;

/**
 * 团队任务依赖接口（Lab3 新增）。
 *
 * <pre>
 * GET    /api/teams/{teamId}/tasks/{taskId}/dependencies                    — 列出前置（成员可读）
 * POST   /api/teams/{teamId}/tasks/{taskId}/dependencies                    — 添加依赖（Admin/Owner）
 * DELETE /api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}  — 删除依赖（Admin/Owner）
 * </pre>
 *
 * <p>对应 {@code docs/api.md} §Lab3 团队任务依赖。
 */
@RestController
@RequestMapping("/api/teams/{teamId}/tasks/{taskId}/dependencies")
public class TeamTaskDependencyController {

    private final TeamTaskDependencyService dependencyService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamTaskDependencyController(
            TeamTaskDependencyService dependencyService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.dependencyService = dependencyService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    @GetMapping
    public Result<ArrayList<TeamDependencyVO>> list(
            @PathVariable long teamId, @PathVariable long taskId) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(
                new ArrayList<>(dependencyService.listDependencies(userId, teamId, taskId)));
    }

    @PostMapping
    public Result<LinkedHashMap<String, Long>> add(
            @PathVariable long teamId,
            @PathVariable long taskId,
            @Valid @RequestBody AddDependencyRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        long newId = dependencyService.addDependency(
                userId, teamId, taskId, request.getDependsOnTaskId());
        LinkedHashMap<String, Long> data = new LinkedHashMap<>();
        data.put("id", newId);
        return Result.success("依赖添加成功", data);
    }

    @DeleteMapping("/{dependsOnTaskId}")
    public Result<Serializable> remove(
            @PathVariable long teamId,
            @PathVariable long taskId,
            @PathVariable long dependsOnTaskId) {
        long userId = currentUserIdProvider.currentUserId();
        dependencyService.removeDependency(userId, teamId, taskId, dependsOnTaskId);
        return Result.successWithoutData("依赖删除成功");
    }
}
