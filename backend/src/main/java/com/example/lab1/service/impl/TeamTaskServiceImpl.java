package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TaskOperationLogService;
import com.example.lab1.service.TeamPermissionService;
import com.example.lab1.service.TeamTaskDependencyService;
import com.example.lab1.service.TeamTaskService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link TeamTaskService} 实现。
 */
@Service
public class TeamTaskServiceImpl implements TeamTaskService {

    private static final String ACTION_TASK_DELETED = "TASK_DELETED";
    private static final String TARGET_TYPE_TEAM_TASK = "TEAM_TASK";

    private final TeamTaskRepository teamTaskRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final TeamPermissionService teamPermissionService;
    private final TeamTaskDependencyService teamTaskDependencyService;
    private final ActivityLogService activityLogService;
    private final TaskOperationLogService taskOperationLogService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamTaskServiceImpl(
            TeamTaskRepository teamTaskRepository,
            TeamMemberRepository teamMemberRepository,
            UserRepository userRepository,
            TeamPermissionService teamPermissionService,
            TeamTaskDependencyService teamTaskDependencyService,
            ActivityLogService activityLogService,
            TaskOperationLogService taskOperationLogService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.teamTaskRepository = teamTaskRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.userRepository = userRepository;
        this.teamPermissionService = teamPermissionService;
        this.teamTaskDependencyService = teamTaskDependencyService;
        this.activityLogService = activityLogService;
        this.taskOperationLogService = taskOperationLogService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    @Override
    public List<TeamTaskVO> listTasks(long userId, long teamId) {
        teamPermissionService.requireMembership(teamId, userId);
        List<TeamTask> entities = teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(teamId);
        Map<Long, String> idToUsername = loadIdToUsername(collectUserIds(entities));
        return entities.stream().map(e -> toVoWithUsernames(e, idToUsername)).toList();
    }

    @Override
    public TeamTaskVO getTask(long userId, long teamId, long taskId) {
        teamPermissionService.requireMembership(teamId, userId);
        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        Map<Long, String> idToUsername = loadIdToUsername(collectUserIds(List.of(task)));
        return toVoWithUsernames(task, idToUsername);
    }

    @Override
    @Transactional
    public long createTask(long userId, long teamId, TeamTaskRequest request) {
        teamPermissionService.requireAdmin(teamId, userId);
        requireAssigneeInTeamIfPresent(teamId, request.getAssigneeId());

        TeamTask entity = new TeamTask();
        entity.setTeamId(teamId);
        entity.setCreatorId(userId);
        entity.setAssigneeId(request.getAssigneeId());
        entity.setTitle(request.getTitle());
        entity.setDescription(request.getDescription());
        entity.setStatus(request.getStatus());
        entity.setPriority(request.getPriority());
        entity.setDueAt(request.getDueAt());
        teamTaskRepository.save(entity);

        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                entity.getId(),
                TaskLogAction.TASK_CREATED,
                TaskLogTargetType.TEAM_TASK,
                entity.getTitle(),
                "创建了任务",
                null);

        return entity.getId();
    }

    @Override
    @Transactional
    public void updateTask(long userId, long teamId, long taskId, TeamTaskRequest request) {
        teamPermissionService.requireAdmin(teamId, userId);
        requireAssigneeInTeamIfPresent(teamId, request.getAssigneeId());

        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        if (request.getStatus() == TeamTask.Status.DONE) {
            teamTaskDependencyService.requireAllPredecessorsDone(teamId, taskId);
        }

        TeamTask.Status oldStatus = task.getStatus();
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus());
        task.setPriority(request.getPriority());
        task.setDueAt(request.getDueAt());
        task.setAssigneeId(request.getAssigneeId());
        teamTaskRepository.save(task);
        recordStatusChangeLogIfNeeded(teamId, taskId, task, oldStatus);
    }

    @Override
    @Transactional
    public void patchStatus(long userId, long teamId, long taskId,
            UpdateTeamTaskStatusRequest request) {
        teamPermissionService.requireMembership(teamId, userId);
        teamPermissionService.requireTaskAssignee(teamId, taskId, userId);
        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        if (request.getStatus() == TeamTask.Status.DONE) {
            teamTaskDependencyService.requireAllPredecessorsDone(teamId, taskId);
        }

        TeamTask.Status oldStatus = task.getStatus();
        task.setStatus(request.getStatus());
        teamTaskRepository.save(task);
        recordStatusChangeLogIfNeeded(teamId, taskId, task, oldStatus);
    }

    @Override
    public void deleteTask(long userId, long teamId, long taskId) {
        teamPermissionService.requireAdmin(teamId, userId);
        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        DependencyImpactVO impact = teamTaskDependencyService.removeAllRelations(teamId, taskId);
        recordDependencyCleanupOnTaskDelete(userId, teamId, taskId, impact);
        teamTaskRepository.delete(task);
    }

    private void recordDependencyCleanupOnTaskDelete(
            long actorId, long teamId, long taskId, DependencyImpactVO impact) {
        if (impact.getTotalRemoved() <= 0) {
            return;
        }
        String payload =
                String.format(
                        "{\"removedAsSuccessor\":%d,\"removedAsPredecessor\":%d,\"totalRemoved\":%d}",
                        impact.getRemovedAsSuccessor(),
                        impact.getRemovedAsPredecessor(),
                        impact.getTotalRemoved());
        activityLogService.record(
                teamId, actorId, ACTION_TASK_DELETED, TARGET_TYPE_TEAM_TASK, taskId, payload);
    }

    private void recordStatusChangeLogIfNeeded(
            long teamId, long taskId, TeamTask task, TeamTask.Status oldStatus) {
        if (oldStatus == task.getStatus()) {
            return;
        }
        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                taskId,
                TaskLogAction.TASK_STATUS_CHANGED,
                TaskLogTargetType.TEAM_TASK,
                task.getTitle(),
                "将任务状态从 " + oldStatus + " 改为 " + task.getStatus(),
                "{\"oldStatus\":\""
                        + oldStatus
                        + "\",\"newStatus\":\""
                        + task.getStatus()
                        + "\"}");
    }

    /**
     * 若请求中指定了负责人，则校验其必须为该团队成员；{@code assigneeId == null} 表示不指派。
     */
    private static Set<Long> collectUserIds(List<TeamTask> tasks) {
        Set<Long> ids = new LinkedHashSet<>();
        for (TeamTask t : tasks) {
            ids.add(t.getCreatorId());
            if (t.getAssigneeId() != null) {
                ids.add(t.getAssigneeId());
            }
        }
        return ids;
    }

    private Map<Long, String> loadIdToUsername(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getUsername));
    }

    private static TeamTaskVO toVoWithUsernames(TeamTask entity, Map<Long, String> idToUsername) {
        TeamTaskVO vo = TeamTaskVO.fromEntity(entity);
        vo.setCreatorName(idToUsername.get(entity.getCreatorId()));
        if (entity.getAssigneeId() != null) {
            vo.setAssigneeName(idToUsername.get(entity.getAssigneeId()));
        }
        return vo;
    }

    private void requireAssigneeInTeamIfPresent(long teamId, Long assigneeId) {
        if (assigneeId == null) {
            return;
        }
        teamMemberRepository
                .findByTeamIdAndUserId(teamId, assigneeId)
                .orElseThrow(
                        () ->
                                new BusinessException(
                                        ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, "指派对象不是该团队成员"));
    }
}
