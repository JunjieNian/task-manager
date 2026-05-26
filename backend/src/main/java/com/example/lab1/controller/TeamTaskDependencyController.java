package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.AddDependencyRequest;
import com.example.lab1.dto.TeamDependencyVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamTaskDependencyService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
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
 * 团队任务依赖 REST 接口（Lab3），与 {@code docs/api.md} §Lab3 团队任务依赖 对应。
 *
 * <p>路径前缀：{@code /api/teams/{teamId}/tasks/{taskId}/dependencies}。均需登录；
 * 成员资格与写权限由 {@link TeamTaskDependencyService} 实现层经 {@code TeamPermissionService}
 * 校验：列表 {@code requireMembership}，增删 {@code requireAdmin}。
 */
@RestController
@Validated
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

    /**
     * 列出团队任务 {@code taskId} 的全部直接前置依赖（团队成员可读）。
     *
     * @param teamId 团队 ID
     * @param taskId 后继（依赖方）团队任务 ID
     */
    @GetMapping
    public Result<ArrayList<TeamDependencyVO>> list(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(
                new ArrayList<>(dependencyService.listDependencies(userId, teamId, taskId)));
    }

    /**
     * 添加依赖：{@code taskId} 依赖请求体中的 {@code dependsOnTaskId}（Admin/Owner）。
     *
     * @param teamId  团队 ID
     * @param taskId  后继任务 ID
     * @param request 前置任务 ID（{@link AddDependencyRequest#getDependsOnTaskId()}）
     * @return 新建依赖边主键 {@code data.id}
     */
    @PostMapping
    public Result<LinkedHashMap<String, Long>> add(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId,
            @Valid @RequestBody AddDependencyRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        long newId =
                dependencyService.addDependency(
                        userId, teamId, taskId, request.getDependsOnTaskId());
        LinkedHashMap<String, Long> data = new LinkedHashMap<>();
        data.put("id", newId);
        return Result.success("依赖添加成功", data);
    }

    /**
     * 删除一条依赖边 {@code taskId → dependsOnTaskId}（Admin/Owner）。
     *
     * @param teamId          团队 ID
     * @param taskId          后继任务 ID
     * @param dependsOnTaskId 前置任务 ID
     */
    @DeleteMapping("/{dependsOnTaskId}")
    public Result<Serializable> remove(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId,
            @PathVariable @Positive(message = "前置任务 ID 必须为正整数") long dependsOnTaskId) {
        long userId = currentUserIdProvider.currentUserId();
        dependencyService.removeDependency(userId, teamId, taskId, dependsOnTaskId);
        return Result.successWithoutData("依赖删除成功");
    }
}
