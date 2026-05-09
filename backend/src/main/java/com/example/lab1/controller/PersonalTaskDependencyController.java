package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.AddDependencyRequest;
import com.example.lab1.dto.PersonalDependencyVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.PersonalTaskDependencyService;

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
 * 个人任务依赖接口（Lab3 新增）。
 *
 * <pre>
 * GET    /api/tasks/{taskId}/dependencies                    — 列出前置（任务所有者）
 * POST   /api/tasks/{taskId}/dependencies                    — 添加依赖（任务所有者）
 * DELETE /api/tasks/{taskId}/dependencies/{dependsOnTaskId}  — 删除依赖（任务所有者）
 * </pre>
 *
 * <p>对应 {@code docs/api.md} §Lab3 个人任务依赖。
 */
@RestController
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

    @GetMapping
    public Result<ArrayList<PersonalDependencyVO>> list(@PathVariable long taskId) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(new ArrayList<>(dependencyService.listDependencies(userId, taskId)));
    }

    @PostMapping
    public Result<LinkedHashMap<String, Long>> add(
            @PathVariable long taskId,
            @Valid @RequestBody AddDependencyRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        long newId = dependencyService.addDependency(userId, taskId, request.getDependsOnTaskId());
        LinkedHashMap<String, Long> data = new LinkedHashMap<>();
        data.put("id", newId);
        return Result.success("依赖添加成功", data);
    }

    @DeleteMapping("/{dependsOnTaskId}")
    public Result<Serializable> remove(
            @PathVariable long taskId, @PathVariable long dependsOnTaskId) {
        long userId = currentUserIdProvider.currentUserId();
        dependencyService.removeDependency(userId, taskId, dependsOnTaskId);
        return Result.successWithoutData("依赖删除成功");
    }
}
