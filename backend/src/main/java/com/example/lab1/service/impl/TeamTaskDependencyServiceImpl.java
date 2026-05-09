package com.example.lab1.service.impl;

import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TeamDependencyVO;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TeamPermissionService;
import com.example.lab1.service.TeamTaskDependencyService;

import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@link TeamTaskDependencyService} 占位实现。
 * <p>
 * 由 {@code feature/backend-task-dependency} 分支负责落地：环检测（DAG）、
 * 跨团队拒绝、DONE 前置校验、删除清理 + 活动日志。
 */
@Service
public class TeamTaskDependencyServiceImpl implements TeamTaskDependencyService {

    private final TeamTaskDependencyRepository dependencyRepository;
    private final TeamTaskRepository teamTaskRepository;
    private final TeamPermissionService teamPermissionService;
    private final ActivityLogService activityLogService;

    public TeamTaskDependencyServiceImpl(
            TeamTaskDependencyRepository dependencyRepository,
            TeamTaskRepository teamTaskRepository,
            TeamPermissionService teamPermissionService,
            ActivityLogService activityLogService) {
        this.dependencyRepository = dependencyRepository;
        this.teamTaskRepository = teamTaskRepository;
        this.teamPermissionService = teamPermissionService;
        this.activityLogService = activityLogService;
    }

    @Override
    public List<TeamDependencyVO> listDependencies(long userId, long teamId, long taskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }

    @Override
    public long addDependency(long userId, long teamId, long taskId, long dependsOnTaskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }

    @Override
    public void removeDependency(long userId, long teamId, long taskId, long dependsOnTaskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }

    @Override
    public void requireAllPredecessorsDone(long teamId, long taskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }

    @Override
    public DependencyImpactVO removeAllRelations(long teamId, long taskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }
}
