package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.TeamPermissionService;
import com.example.lab1.service.TeamTaskService;
import java.util.List;
import org.springframework.stereotype.Service;

/**
 * {@link TeamTaskService} 实现。
 */
@Service
public class TeamTaskServiceImpl implements TeamTaskService {

    private final TeamTaskRepository teamTaskRepository;
    private final TeamPermissionService teamPermissionService;

    public TeamTaskServiceImpl(
            TeamTaskRepository teamTaskRepository, TeamPermissionService teamPermissionService) {
        this.teamTaskRepository = teamTaskRepository;
        this.teamPermissionService = teamPermissionService;
    }

    @Override
    public List<TeamTaskVO> listTasks(long userId, long teamId) {
        teamPermissionService.requireMembership(teamId, userId);
        List<TeamTask> entities = teamTaskRepository.findByTeamId(teamId);
        return entities.stream().map(TeamTaskVO::fromEntity).toList();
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
        return TeamTaskVO.fromEntity(task);
    }

    @Override
    public long createTask(long userId, long teamId, TeamTaskRequest request) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public void updateTask(long userId, long teamId, long taskId, TeamTaskRequest request) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public void patchStatus(long userId, long teamId, long taskId,
            UpdateTeamTaskStatusRequest request) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public void deleteTask(long userId, long teamId, long taskId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }
}
