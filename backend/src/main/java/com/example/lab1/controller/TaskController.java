package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.PageResult;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.dto.TaskVO;
import com.example.lab1.entity.Task;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TaskService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;
import java.util.LinkedHashMap;

/**
 * 个人任务 REST 接口，与 api.md §6 一致。
 */
@RestController
@Validated
@RequestMapping("/api/tasks")
public class TaskController {

    private final TaskService taskService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TaskController(TaskService taskService, CurrentUserIdProvider currentUserIdProvider) {
        this.taskService = taskService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    /**
     * api.md §6.1 分页列表。
     */
    @GetMapping
    public Result<PageResult<TaskVO>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int pageSize,
            @RequestParam(required = false) Task.Status status,
            @RequestParam(required = false) Task.Priority priority,
            @RequestParam(required = false) String keyword) {
        long userId = currentUserIdProvider.currentUserId();
        PageResult<TaskVO> data =
                taskService.listTasks(userId, page, pageSize, status, priority, keyword);
        return Result.success(data);
    }

    /**
     * api.md §6.2 任务详情。
     */
    @GetMapping("/{id}")
    public Result<TaskVO> getById(@PathVariable @Positive(message = "任务 ID 必须为正整数") long id) {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(taskService.getTask(userId, id));
    }

    /**
     * api.md §6.3 创建任务。
     */
    @PostMapping
    public Result<LinkedHashMap<String, Long>> create(@Valid @RequestBody TaskRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        long newId = taskService.createTask(userId, request);
        LinkedHashMap<String, Long> data = new LinkedHashMap<>();
        data.put("id", newId);
        return Result.success("创建成功", data);
    }

    /**
     * api.md §6.4 更新任务。
     */
    @PutMapping("/{id}")
    public Result<Serializable> update(
            @PathVariable @Positive(message = "任务 ID 必须为正整数") long id,
            @Valid @RequestBody TaskRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        taskService.updateTask(userId, id, request);
        return Result.successWithoutData("更新成功");
    }

    /**
     * api.md §6.5 删除任务。
     */
    @DeleteMapping("/{id}")
    public Result<Serializable> delete(@PathVariable @Positive(message = "任务 ID 必须为正整数") long id) {
        long userId = currentUserIdProvider.currentUserId();
        taskService.deleteTask(userId, id);
        return Result.successWithoutData("删除成功");
    }
}
