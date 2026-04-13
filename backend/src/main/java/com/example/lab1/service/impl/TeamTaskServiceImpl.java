package com.example.lab1.service.impl;

import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.service.TeamTaskService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@link TeamTaskService} 实现。
 *
 * <p>TODO: Lab2 — 注入 TeamTaskRepository, TeamPermissionService，实现各方法。
 */
@Service
public class TeamTaskServiceImpl implements TeamTaskService {

    // TODO: 注入依赖

    @Override
    public List<TeamTaskVO> listTasks(long userId, long teamId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public TeamTaskVO getTask(long userId, long teamId, long taskId) {
        throw new UnsupportedOperationException("TODO: Lab2");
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
