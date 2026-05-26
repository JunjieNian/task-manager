package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.PersonalDependencyVO;
import com.example.lab1.entity.PersonalTaskDependency;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.service.PersonalTaskDependencyService;
import com.example.lab1.service.util.DependencyGraphChecker;

import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * {@link PersonalTaskDependencyService} 实现：个人任务依赖的增删查、DONE 前置校验与删除清理。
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
        requireOwnedTask(userId, taskId);
        List<PersonalDependencyVO> result = new ArrayList<>();
        for (PersonalTaskDependency edge : dependencyRepository.findByTaskId(taskId)) {
            Task predecessor = requirePredecessorTask(userId, edge.getDependsOnTaskId());
            result.add(toVo(edge, predecessor));
        }
        return result;
    }

    @Override
    @Transactional
    public long addDependency(long userId, long taskId, long dependsOnTaskId) {
        Task task = requireOwnedTask(userId, taskId);
        Task dependsOnTask = requireOwnedDependsOnTask(userId, dependsOnTaskId);
        validateSuccessorState(task, dependsOnTask);

        if (dependencyRepository
                .findByTaskIdAndDependsOnTaskId(taskId, dependsOnTaskId)
                .isPresent()) {
            throw new BusinessException(ErrorCode.CONFLICT, "该依赖关系已存在");
        }

        Map<Long, List<Long>> adjacency = loadAdjacencyForCycleCheck();
        if (DependencyGraphChecker.wouldCreateCycle(taskId, dependsOnTaskId, adjacency)) {
            throw new BusinessException(ErrorCode.DEPENDENCY_CYCLE, "添加依赖将导致环");
        }

        PersonalTaskDependency edge = new PersonalTaskDependency();
        edge.setTaskId(taskId);
        edge.setDependsOnTaskId(dependsOnTaskId);
        try {
            return dependencyRepository.save(edge).getId();
        } catch (DataIntegrityViolationException ex) {
            throw new BusinessException(ErrorCode.CONFLICT, "该依赖关系已存在");
        }
    }

    @Override
    @Transactional
    public void removeDependency(long userId, long taskId, long dependsOnTaskId) {
        requireOwnedTask(userId, taskId);
        PersonalTaskDependency edge =
                dependencyRepository
                        .findByTaskIdAndDependsOnTaskId(taskId, dependsOnTaskId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.DEPENDENCY_NOT_FOUND, "依赖关系不存在"));
        dependencyRepository.delete(edge);
    }

    @Override
    public void requireAllPredecessorsDone(long taskId) {
        List<PersonalTaskDependency> edges = dependencyRepository.findByTaskId(taskId);
        long pending =
                edges.stream()
                        .filter(
                                edge ->
                                        !isDone(
                                                taskRepository
                                                        .findById(edge.getDependsOnTaskId())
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
    public DependencyImpactVO removeAllRelations(long taskId) {
        int asSuccessor = dependencyRepository.findByTaskId(taskId).size();
        int asPredecessor = dependencyRepository.findByDependsOnTaskId(taskId).size();
        dependencyRepository.deleteAllRelationsByTaskId(taskId);
        return new DependencyImpactVO(asSuccessor, asPredecessor);
    }

    private Task requireOwnedTask(long userId, long taskId) {
        return taskRepository
                .findByIdAndUserId(taskId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));
    }

    private Task requireOwnedDependsOnTask(long userId, long dependsOnTaskId) {
        var ownedTask = taskRepository.findByIdAndUserId(dependsOnTaskId, userId);
        if (ownedTask.isPresent()) {
            return ownedTask.get();
        }
        if (taskRepository.findById(dependsOnTaskId).isPresent()) {
            throw new BusinessException(
                    ErrorCode.DEPENDENCY_NOT_SAME_SCOPE, "不能依赖其他用户的任务");
        }
        throw new BusinessException(ErrorCode.NOT_FOUND, "任务不存在");
    }

    private static void validateSuccessorState(Task task, Task dependsOnTask) {
        if (task.getStatus() == Task.Status.DONE && dependsOnTask.getStatus() != Task.Status.DONE) {
            throw new BusinessException(
                    ErrorCode.BLOCKED_BY_DEPENDENCY, "已完成任务不能添加未完成的前置任务");
        }
    }

    private Task requirePredecessorTask(long userId, long dependsOnTaskId) {
        return taskRepository
                .findByIdAndUserId(dependsOnTaskId, userId)
                .orElseThrow(() -> new BusinessException(ErrorCode.NOT_FOUND, "前置任务不存在"));
    }

    private static boolean isDone(Task task) {
        return task != null && task.getStatus() == Task.Status.DONE;
    }

    private Map<Long, List<Long>> loadAdjacencyForCycleCheck() {
        return DependencyGraphChecker.buildAdjacencyFromEdges(
                dependencyRepository.findAll().stream().map(StoredEdge::from).toList());
    }

    private record StoredEdge(long taskId, long dependsOnTaskId)
            implements DependencyGraphChecker.TaskDependencyEdge {

        private static StoredEdge from(PersonalTaskDependency entity) {
            return new StoredEdge(entity.getTaskId(), entity.getDependsOnTaskId());
        }
    }

    private static PersonalDependencyVO toVo(PersonalTaskDependency edge, Task predecessor) {
        PersonalDependencyVO vo = new PersonalDependencyVO();
        vo.setId(edge.getId());
        vo.setTaskId(edge.getTaskId());
        vo.setDependsOnTaskId(edge.getDependsOnTaskId());
        vo.setDependsOnTitle(predecessor.getTitle());
        vo.setDependsOnStatus(predecessor.getStatus().name());
        vo.setCreatedAt(edge.getCreatedAt());
        return vo;
    }
}
