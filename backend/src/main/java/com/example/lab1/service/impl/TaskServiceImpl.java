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

import java.util.List;

/**
 * 任务业务实现：分页索引从 0（Spring Data）与 api 从 1 的换算在此完成。
 */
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

        // 记录创建任务操作日志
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

        // 保存旧状态，用于判断状态是否发生变更
        Task.Status oldStatus = task.getStatus();

        // 应用修改（此时 task 对象的字段会被覆盖）
        applyRequest(task, request);

        // 如果状态发生了变化，记录状态变更日志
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
    }

    @Override
    @Transactional
    public void deleteTask(long userId, long taskId) {
        Task task =
                taskRepository
                        .findByIdAndUserId(taskId, userId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));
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
}