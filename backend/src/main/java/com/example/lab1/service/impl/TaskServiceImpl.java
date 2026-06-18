package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.PageResult;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.dto.TaskVO;
import com.example.lab1.entity.Task;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.repository.TaskSpecifications;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.PersonalTaskDependencyService;
import com.example.lab1.service.TaskOperationLogService;
import com.example.lab1.service.TaskService;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
public class TaskServiceImpl implements TaskService {

    private static final int MIN_PAGE = 1;
    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 50;

    private final TaskRepository taskRepository;
    private final PersonalTaskDependencyService personalTaskDependencyService;
    private final TaskOperationLogService taskOperationLogService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TaskServiceImpl(
            TaskRepository taskRepository,
            PersonalTaskDependencyService personalTaskDependencyService,
            TaskOperationLogService taskOperationLogService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.taskRepository = taskRepository;
        this.personalTaskDependencyService = personalTaskDependencyService;
        this.taskOperationLogService = taskOperationLogService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    @Override
    public PageResult<TaskVO> listTasks(
            long userId,
            int page,
            int pageSize,
            Task.Status status,
            Task.Priority priority,
            String keyword) {
        validatePaging(page, pageSize);
        Specification<Task> spec =
                TaskSpecifications.buildListSpec(userId, status, priority, keyword)
                        .and(TaskSpecifications.orderByStatusDueAtPriorityUpdatedAt());
        PageRequest pageable = PageRequest.of(page - 1, pageSize);
        Page<Task> p = taskRepository.findAll(spec, pageable);
        List<TaskVO> list = p.getContent().stream().map(TaskVO::fromEntity).toList();
        return new PageResult<>(list, p.getTotalElements(), page, pageSize);
    }

    @Override
    public TaskVO getTask(long userId, long taskId) {
        Task task =
                taskRepository
                        .findByIdAndUserId(taskId, userId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));
        return TaskVO.fromEntity(task);
    }

    @Override
    @Transactional
    public long createTask(long userId, TaskRequest request) {
        Task task = new Task();
        task.setUserId(userId);
        applyRequest(task, request);
        taskRepository.save(task);

        taskOperationLogService.recordPersonalTaskAction(
                userId,
                currentUserIdProvider.currentUserId(),
                task.getId(),
                TaskLogAction.TASK_CREATED,
                TaskLogTargetType.PERSONAL_TASK,
                task.getTitle(),
                "创建了任务",
                null
        );

        return task.getId();
    }

    @Override
    @Transactional
    public void updateTask(long userId, long taskId, TaskRequest request) {
        Task task =
                taskRepository
                        .findByIdAndUserId(taskId, userId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));
        if (request.getStatus() == Task.Status.DONE) {
            personalTaskDependencyService.requireAllPredecessorsDone(taskId);
        }

        // 保存修改前的值，用于比较
        Task.Status oldStatus = task.getStatus();
        String oldTitle = task.getTitle();
        String oldDescription = task.getDescription();
        Task.Priority oldPriority = task.getPriority();
        java.time.LocalDateTime oldDueAt = task.getDueAt();

        applyRequest(task, request);

        // 状态变更日志
        if (oldStatus != task.getStatus()) {
            taskOperationLogService.recordPersonalTaskAction(
                    userId,
                    currentUserIdProvider.currentUserId(),
                    task.getId(),
                    TaskLogAction.TASK_STATUS_CHANGED,
                    TaskLogTargetType.PERSONAL_TASK,
                    task.getTitle(),
                    "将任务状态从 " + oldStatus + " 改为 " + task.getStatus(),
                    "{\"oldStatus\":\"" + oldStatus + "\",\"newStatus\":\"" + task.getStatus() + "\"}"
            );
        }

        // 基本信息变更日志（标题、描述、优先级、截止时间）
        List<String> changedFields = new ArrayList<>();
        if (!oldTitle.equals(task.getTitle())) {
            changedFields.add("标题");
        }
        if (!nullableEquals(oldDescription, task.getDescription())) {
            changedFields.add("描述");
        }
        if (oldPriority != task.getPriority()) {
            changedFields.add("优先级");
        }
        if (!nullableEquals(oldDueAt, task.getDueAt())) {
            changedFields.add("截止时间");
        }

        if (!changedFields.isEmpty()) {
            String summary = "修改了任务" + String.join("、", changedFields);
            String detail = buildInfoChangeDetail(oldTitle, oldDescription, oldPriority, oldDueAt,
                    task.getTitle(), task.getDescription(), task.getPriority(), task.getDueAt());
            taskOperationLogService.recordPersonalTaskAction(
                    userId,
                    currentUserIdProvider.currentUserId(),
                    task.getId(),
                    TaskLogAction.TASK_UPDATED,
                    TaskLogTargetType.PERSONAL_TASK,
                    task.getTitle(),
                    summary,
                    detail
            );
        }
    }

    @Override
    @Transactional
    public void deleteTask(long userId, long taskId) {
        Task task =
                taskRepository
                        .findByIdAndUserId(taskId, userId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));

        // 在删除前记录日志，保留必要快照
        taskOperationLogService.recordPersonalTaskAction(
                userId,
                currentUserIdProvider.currentUserId(),
                task.getId(),
                TaskLogAction.TASK_DELETED,
                TaskLogTargetType.PERSONAL_TASK,
                task.getTitle(),
                "删除了任务",
                null
        );

        personalTaskDependencyService.removeAllRelations(taskId);
        taskRepository.delete(task);
    }

    private static void validatePaging(int page, int pageSize) {
        if (page < MIN_PAGE) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "页码须从 1 开始");
        }
        if (pageSize < MIN_PAGE_SIZE || pageSize > MAX_PAGE_SIZE) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "每页条数须在 1-50 之间");
        }
    }

    private static void applyRequest(Task task, TaskRequest request) {
        task.setTitle(request.getTitle().trim());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus());
        task.setPriority(request.getPriority());
        task.setDueAt(request.getDueAt());
    }

    private static boolean nullableEquals(Object a, Object b) {
        if (a == null && b == null) return true;
        if (a == null || b == null) return false;
        return a.equals(b);
    }

    private static String buildInfoChangeDetail(
            String oldTitle, String oldDesc, Task.Priority oldPriority, java.time.LocalDateTime oldDueAt,
            String newTitle, String newDesc, Task.Priority newPriority, java.time.LocalDateTime newDueAt) {
        StringBuilder json = new StringBuilder("{");
        appendChange(json, "title", oldTitle, newTitle);
        appendChange(json, "description", oldDesc, newDesc);
        appendChange(json, "priority", oldPriority == null ? null : oldPriority.name(),
                newPriority == null ? null : newPriority.name());
        appendChange(json, "dueAt", oldDueAt == null ? null : oldDueAt.toString(),
                newDueAt == null ? null : newDueAt.toString());
        // 移除最后一个逗号
        if (json.charAt(json.length() - 1) == ',') {
            json.deleteCharAt(json.length() - 1);
        }
        json.append("}");
        return json.toString();
    }

    private static void appendChange(StringBuilder json, String field, String oldVal, String newVal) {
        if (!nullableEquals(oldVal, newVal)) {
            json.append("\"").append(field).append("\":{\"old\":\"")
                    .append(escapeJson(oldVal))
                    .append("\",\"new\":\"")
                    .append(escapeJson(newVal))
                    .append("\"},");
        }
    }

    private static String escapeJson(String s) {
        if (s == null) return "null";
        return s.replace("\\", "\\\\")
                .replace("\"", "\\\"")
                .replace("\n", "\\n")
                .replace("\r", "\\r")
                .replace("\t", "\\t");
    }
}