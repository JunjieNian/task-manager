package com.example.lab1.service.impl;

import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.PersonalDependencyVO;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.service.PersonalTaskDependencyService;

import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@link PersonalTaskDependencyService} 占位实现。
 * <p>
 * 由 {@code feature/backend-task-dependency} 分支负责落地：环检测、跨用户校验、
 * DONE 前置校验、删除清理。当前阶段仅提供注入骨架。
 */
@Service
public class PersonalTaskDependencyServiceImpl implements PersonalTaskDependencyService {

    private final PersonalTaskDependencyRepository dependencyRepository;
    private final TaskRepository taskRepository;

    public PersonalTaskDependencyServiceImpl(
            PersonalTaskDependencyRepository dependencyRepository,
            TaskRepository taskRepository) {
        this.dependencyRepository = dependencyRepository;
        this.taskRepository = taskRepository;
    }

    @Override
    public List<PersonalDependencyVO> listDependencies(long userId, long taskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }

    @Override
    public long addDependency(long userId, long taskId, long dependsOnTaskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }

    @Override
    public void removeDependency(long userId, long taskId, long dependsOnTaskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }

    @Override
    public void requireAllPredecessorsDone(long taskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }

    @Override
    public DependencyImpactVO removeAllRelations(long taskId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-task-dependency");
    }
}
