package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TeamDependencyVO;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.TeamTaskDependency;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TaskOperationLogService;
import com.example.lab1.service.TeamPermissionService;
import com.example.lab1.service.TeamTaskDependencyService;
import com.example.lab1.service.util.DependencyGraphChecker;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * {@link TeamTaskDependencyService} 实现：团队任务依赖增删查、DONE 前置校验与删除清理。
 */
@Service
public class TeamTaskDependencyServiceImpl implements TeamTaskDependencyService {

    private final TeamTaskDependencyRepository dependencyRepository;
    private final TeamTaskRepository teamTaskRepository;
    private final TeamPermissionService teamPermissionService;
    private final TaskOperationLogService taskOperationLogService;
    private final CurrentUserIdProvider currentUserIdProvider;
    @SuppressWarnings("unused")
    private final ActivityLogService activityLogService;

    public TeamTaskDependencyServiceImpl(
            TeamTaskDependencyRepository dependencyRepository,
            TeamTaskRepository teamTaskRepository,
            TeamPermissionService teamPermissionService,
            TaskOperationLogService taskOperationLogService,
            CurrentUserIdProvider currentUserIdProvider,
            ActivityLogService activityLogService) {
        this.dependencyRepository = dependencyRepository;
        this.teamTaskRepository = teamTaskRepository;
        this.teamPermissionService = teamPermissionService;
        this.taskOperationLogService = taskOperationLogService;
        this.currentUserIdProvider = currentUserIdProvider;
        this.activityLogService = activityLogService;
    }

    @Override
    public List<TeamDependencyVO> listDependencies(long userId, long teamId, long taskId) {
        teamPermissionService.requireMembership(teamId, userId);
        requireTeamTask(teamId, taskId);
        List<TeamDependencyVO> result = new ArrayList<>();
        for (TeamTaskDependency edge : dependencyRepository.findByTeamIdAndTaskId(teamId, taskId)) {
            TeamTask predecessor = requireTeamTask(teamId, edge.getDependsOnTaskId());
            result.add(toVo(edge, predecessor));
        }
        return result;
    }

    @Override
    @Transactional
    public long addDependency(long userId, long teamId, long taskId, long dependsOnTaskId) {
        teamPermissionService.requireAdmin(teamId, userId);
        TeamTask task = requireTeamTask(teamId, taskId);
        TeamTask dependsOnTask = requireDependsOnTeamTask(teamId, dependsOnTaskId);
        validateSuccessorState(task, dependsOnTask);

        if (dependencyRepository
                .findByTeamIdAndTaskIdAndDependsOnTaskId(teamId, taskId, dependsOnTaskId)
                .isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "该依赖关系已存在");
        }

        Map<Long, List<Long>> adjacency = loadAdjacencyForCycleCheck(teamId);
        if (DependencyGraphChecker.wouldCreateCycle(taskId, dependsOnTaskId, adjacency)) {
            throw new BusinessException(ErrorCode.DEPENDENCY_CYCLE, "添加依赖将导致环");
        }

        TeamTaskDependency edge = new TeamTaskDependency();
        edge.setTeamId(teamId);
        edge.setTaskId(taskId);
        edge.setDependsOnTaskId(dependsOnTaskId);
        try {
            long edgeId = dependencyRepository.save(edge).getId();
            recordDependencyAddedLog(teamId, taskId, task.getTitle(), dependsOnTaskId, dependsOnTask.getTitle());
            return edgeId;
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(ErrorCode.CONFLICT, "该依赖关系已存在");
        }
    }

    @Override
    @Transactional
    public void removeDependency(long userId, long teamId, long taskId, long dependsOnTaskId) {
        teamPermissionService.requireAdmin(teamId, userId);
        TeamTask task = requireTeamTask(teamId, taskId);
        TeamTask dependsOnTask = requireTeamTask(teamId, dependsOnTaskId);
        TeamTaskDependency edge =
                dependencyRepository
                        .findByTeamIdAndTaskIdAndDependsOnTaskId(teamId, taskId, dependsOnTaskId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.DEPENDENCY_NOT_FOUND, "依赖关系不存在"));
        recordDependencyRemovedLog(
                teamId, taskId, task.getTitle(), dependsOnTaskId, dependsOnTask.getTitle());
        dependencyRepository.delete(edge);
    }

    @Override
    public void requireAllPredecessorsDone(long teamId, long taskId) {
        List<TeamTaskDependency> edges =
                dependencyRepository.findByTeamIdAndTaskId(teamId, taskId);
        long pending =
                edges.stream()
                        .filter(
                                edge ->
                                        !isDone(
                                                teamTaskRepository
                                                        .findByIdAndTeamId(
                                                                edge.getDependsOnTaskId(), teamId)
                                                        .orElse(null)))
                        .count();
        if (pending > 0) {
            throw new BusinessException(
                    ErrorCode.BLOCKED_BY_DEPENDENCY,
                    "还有 " + pending + " 个前置任务未完成");
        }
    }

    @Override
    @Transactional
    public DependencyImpactVO removeAllRelations(long teamId, long taskId) {
        int asSuccessor = dependencyRepository.findByTeamIdAndTaskId(teamId, taskId).size();
        int asPredecessor =
                dependencyRepository.findByTeamIdAndDependsOnTaskId(teamId, taskId).size();
        dependencyRepository.deleteAllRelationsByTaskId(teamId, taskId);
        return new DependencyImpactVO(asSuccessor, asPredecessor);
    }

    private void recordDependencyAddedLog(
            long teamId,
            long taskId,
            String taskTitle,
            long dependsOnTaskId,
            String dependsOnTitle) {
        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                taskId,
                TaskLogAction.TASK_DEPENDENCY_ADDED,
                TaskLogTargetType.TASK_DEPENDENCY,
                taskTitle,
                "添加了前置任务依赖",
                buildDependencyDetailJson(dependsOnTaskId, dependsOnTitle));
    }

    private void recordDependencyRemovedLog(
            long teamId,
            long taskId,
            String taskTitle,
            long dependsOnTaskId,
            String dependsOnTitle) {
        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                taskId,
                TaskLogAction.TASK_DEPENDENCY_REMOVED,
                TaskLogTargetType.TASK_DEPENDENCY,
                taskTitle,
                "移除了前置任务依赖",
                buildDependencyDetailJson(dependsOnTaskId, dependsOnTitle));
    }

    private static String buildDependencyDetailJson(long dependsOnTaskId, String dependsOnTitle) {
        return "{\"dependsOnTaskId\":"
                + dependsOnTaskId
                + ",\"dependsOnTitle\":"
                + jsonValue(dependsOnTitle)
                + "}";
    }

    private static String jsonValue(String value) {
        if (value == null) {
            return "null";
        }
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\"";
    }

    private TeamTask requireTeamTask(long teamId, long taskId) {
        return teamTaskRepository
                .findByIdAndTeamId(taskId, teamId)
                .orElseThrow(
                        () ->
                                new BusinessException(
                                        ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
    }

    private TeamTask requireDependsOnTeamTask(long teamId, long dependsOnTaskId) {
        var task = teamTaskRepository.findByIdAndTeamId(dependsOnTaskId, teamId);
        if (task.isPresent()) {
            return task.get();
        }
        if (teamTaskRepository.findById(dependsOnTaskId).isPresent()) {
            throw new BusinessException(
                    ErrorCode.DEPENDENCY_NOT_SAME_SCOPE, "不能依赖其他团队的任务");
        }
        throw new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在");
    }

    private static void validateSuccessorState(TeamTask task, TeamTask dependsOnTask) {
        if (task.getStatus() == TeamTask.Status.DONE
                && dependsOnTask.getStatus() != TeamTask.Status.DONE) {
            throw new BusinessException(
                    ErrorCode.BLOCKED_BY_DEPENDENCY, "已完成任务不能添加未完成的前置任务");
        }
    }

    private static boolean isDone(TeamTask task) {
        return task != null && task.getStatus() == TeamTask.Status.DONE;
    }

    private Map<Long, List<Long>> loadAdjacencyForCycleCheck(long teamId) {
        return DependencyGraphChecker.buildAdjacencyFromEdges(
                dependencyRepository.findByTeamId(teamId).stream().map(StoredEdge::from).toList());
    }

    private record StoredEdge(long taskId, long dependsOnTaskId)
            implements DependencyGraphChecker.TaskDependencyEdge {

        private static StoredEdge from(TeamTaskDependency entity) {
            return new StoredEdge(entity.getTaskId(), entity.getDependsOnTaskId());
        }
    }

    private static TeamDependencyVO toVo(TeamTaskDependency edge, TeamTask predecessor) {
        TeamDependencyVO vo = new TeamDependencyVO();
        vo.setId(edge.getId());
        vo.setTeamId(edge.getTeamId());
        vo.setTaskId(edge.getTaskId());
        vo.setDependsOnTaskId(edge.getDependsOnTaskId());
        vo.setDependsOnTitle(predecessor.getTitle());
        vo.setDependsOnStatus(predecessor.getStatus().name());
        vo.setCreatedAt(edge.getCreatedAt());
        return vo;
    }
}
