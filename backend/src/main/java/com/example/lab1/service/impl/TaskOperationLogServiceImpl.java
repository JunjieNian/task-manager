package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.entity.PersonalTaskLog;
import com.example.lab1.entity.Task;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.TeamTaskLog;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskLogRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.service.TaskOperationLogService;
import com.example.lab1.service.TeamPermissionService;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * {@link TaskOperationLogService} 的默认实现。
 * <p>
 * 当前 init 阶段先完成日志表读写能力与权限兜底；
 * 团队任务日志写入由 {@link com.example.lab1.service.impl.TeamTaskServiceImpl} 接入，
 * 查询由 {@link com.example.lab1.controller.TeamTaskLogController} 暴露 HTTP 接口。
 */
@Service
public class TaskOperationLogServiceImpl implements TaskOperationLogService {

    private final PersonalTaskLogRepository personalTaskLogRepository;
    private final TeamTaskLogRepository teamTaskLogRepository;
    private final TaskRepository taskRepository;
    private final TeamTaskRepository teamTaskRepository;
    private final UserRepository userRepository;
    private final TeamPermissionService teamPermissionService;

    public TaskOperationLogServiceImpl(
            PersonalTaskLogRepository personalTaskLogRepository,
            TeamTaskLogRepository teamTaskLogRepository,
            TaskRepository taskRepository,
            TeamTaskRepository teamTaskRepository,
            UserRepository userRepository,
            TeamPermissionService teamPermissionService) {
        this.personalTaskLogRepository = personalTaskLogRepository;
        this.teamTaskLogRepository = teamTaskLogRepository;
        this.taskRepository = taskRepository;
        this.teamTaskRepository = teamTaskRepository;
        this.userRepository = userRepository;
        this.teamPermissionService = teamPermissionService;
    }

    @Override
    @Transactional
    public void recordPersonalTaskAction(
            long ownerUserId,
            long actorId,
            long taskId,
            TaskLogAction action,
            TaskLogTargetType targetType,
            String taskTitleSnapshot,
            String summary,
            String detailJson) {
        validateRecordArgs(action, targetType, summary);

        PersonalTaskLog log = new PersonalTaskLog();
        log.setTaskId(taskId);
        log.setOwnerUserId(ownerUserId);
        log.setActorId(actorId);
        log.setActorNameSnapshot(resolveActorName(actorId));
        log.setAction(action);
        log.setTargetType(targetType);
        log.setSummary(summary.trim());
        log.setDetailJson(detailJson);
        log.setTaskTitleSnapshot(taskTitleSnapshot);
        personalTaskLogRepository.save(log);
    }

    @Override
    @Transactional
    public void recordTeamTaskAction(
            long teamId,
            long actorId,
            long taskId,
            TaskLogAction action,
            TaskLogTargetType targetType,
            String taskTitleSnapshot,
            String summary,
            String detailJson) {
        validateRecordArgs(action, targetType, summary);

        TeamTaskLog log = new TeamTaskLog();
        log.setTeamId(teamId);
        log.setTaskId(taskId);
        log.setActorId(actorId);
        log.setActorNameSnapshot(resolveActorName(actorId));
        log.setAction(action);
        log.setTargetType(targetType);
        log.setSummary(summary.trim());
        log.setDetailJson(detailJson);
        log.setTaskTitleSnapshot(taskTitleSnapshot);
        teamTaskLogRepository.save(log);
    }

    @Override
    public List<TaskLogVO> listPersonalTaskLogs(long userId, long taskId, int limit) {
        Task task =
                taskRepository.findByIdAndUserId(taskId, userId)
                        .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));
        PageRequest pageable = PageRequest.of(0, safeLimit(limit));
        return personalTaskLogRepository
                .findByTaskIdAndOwnerUserIdOrderByCreatedAtDescIdDesc(task.getId(), userId, pageable)
                .stream()
                .map(TaskOperationLogServiceImpl::toVo)
                .toList();
    }

    @Override
    public List<TaskLogVO> listTeamTaskLogs(long userId, long teamId, long taskId, int limit) {
        teamPermissionService.requireMembership(teamId, userId);
        TeamTask task =
                teamTaskRepository.findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () -> new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        PageRequest pageable = PageRequest.of(0, safeLimit(limit));
        return teamTaskLogRepository
                .findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(teamId, task.getId(), pageable)
                .stream()
                .map(TaskOperationLogServiceImpl::toVo)
                .toList();
    }

    private static void validateRecordArgs(
            TaskLogAction action, TaskLogTargetType targetType, String summary) {
        if (action == null) {
            throw new IllegalArgumentException("action must not be null");
        }
        if (targetType == null) {
            throw new IllegalArgumentException("targetType must not be null");
        }
        if (summary == null || summary.isBlank()) {
            throw new IllegalArgumentException("summary must not be blank");
        }
    }

    private String resolveActorName(long actorId) {
        return userRepository.findById(actorId)
                .map(User::getUsername)
                .orElse("Unknown");
    }

    private static int safeLimit(int limit) {
        if (limit <= 0) {
            return 20;
        }
        return Math.min(limit, 100);
    }

    private static TaskLogVO toVo(PersonalTaskLog entity) {
        TaskLogVO vo = new TaskLogVO();
        vo.setId(entity.getId());
        vo.setTaskId(entity.getTaskId());
        vo.setTeamId(null);
        vo.setActorId(entity.getActorId());
        vo.setActorName(entity.getActorNameSnapshot());
        vo.setAction(entity.getAction());
        vo.setTargetType(entity.getTargetType());
        vo.setSummary(entity.getSummary());
        vo.setDetailJson(entity.getDetailJson());
        vo.setTaskTitleSnapshot(entity.getTaskTitleSnapshot());
        vo.setCreatedAt(entity.getCreatedAt());
        return vo;
    }

    private static TaskLogVO toVo(TeamTaskLog entity) {
        TaskLogVO vo = new TaskLogVO();
        vo.setId(entity.getId());
        vo.setTaskId(entity.getTaskId());
        vo.setTeamId(entity.getTeamId());
        vo.setActorId(entity.getActorId());
        vo.setActorName(entity.getActorNameSnapshot());
        vo.setAction(entity.getAction());
        vo.setTargetType(entity.getTargetType());
        vo.setSummary(entity.getSummary());
        vo.setDetailJson(entity.getDetailJson());
        vo.setTaskTitleSnapshot(entity.getTaskTitleSnapshot());
        vo.setCreatedAt(entity.getCreatedAt());
        return vo;
    }
}
