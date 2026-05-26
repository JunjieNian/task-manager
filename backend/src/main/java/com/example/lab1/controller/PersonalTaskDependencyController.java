package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.AddDependencyRequest;
import com.example.lab1.dto.PersonalDependencyVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.PersonalTaskDependencyService;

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
 * 个人任务依赖 REST 接口（Lab3），与 {@code docs/api.md} §Lab3 个人任务依赖 对应。
 *
 * <p>路径前缀：{@code /api/tasks/{taskId}/dependencies}。均需登录；业务权限由
 * {@link PersonalTaskDependencyService} 按任务所有者校验。
 */
@RestController
@Validated
@RequestMapping("/api/tasks/{taskId}/dependencies")
public class PersonalTaskDependencyController {

    private final PersonalTaskDependencyService dependencyService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public PersonalTaskDependencyController(
            PersonalTaskDependencyService dependencyService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.dependencyService = dependencyService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    /**
     * 列出 {@code taskId} 的全部直接前置依赖。
     *
     * @param taskId 后继（依赖方）个人任务 ID
     */
    @GetMapping
    public Result<ArrayList<PersonalDependencyVO>> list(
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(new ArrayList<>(dependencyService.listDependencies(userId, taskId)));
    }

    /**
     * 添加依赖：{@code taskId} 依赖请求体中的 {@code dependsOnTaskId}。
     *
     * @param taskId  后继任务 ID
     * @param request 前置任务 ID（{@link AddDependencyRequest#getDependsOnTaskId()}）
     * @return 新建依赖边主键 {@code data.id}
     */
    @PostMapping
    public Result<LinkedHashMap<String, Long>> add(
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId,
            @Valid @RequestBody AddDependencyRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        long newId =
                dependencyService.addDependency(userId, taskId, request.getDependsOnTaskId());
        LinkedHashMap<String, Long> data = new LinkedHashMap<>();
        data.put("id", newId);
        return Result.success("依赖添加成功", data);
    }

    /**
     * 删除一条依赖边 {@code taskId → dependsOnTaskId}。
     *
     * @param taskId           后继任务 ID
     * @param dependsOnTaskId  前置任务 ID
     */
    @DeleteMapping("/{dependsOnTaskId}")
    public Result<Serializable> remove(
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long taskId,
            @PathVariable @Positive(message = "前置任务 ID 必须为正整数") long dependsOnTaskId) {
        long userId = currentUserIdProvider.currentUserId();
        dependencyService.removeDependency(userId, taskId, dependsOnTaskId);
        return Result.successWithoutData("依赖删除成功");
    }
}
