package com.example.lab1.service;

import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.PersonalDependencyVO;

import java.util.List;

/**
 * 个人任务依赖业务接口（Lab3 新增），与 {@code api.md} §Lab3 个人任务依赖 对应。
 * <p>
 * 与 {@link TeamTaskDependencyService} 形成策略模式：核心算法（环检测、DONE 校验）
 * 抽到 {@code service.util.DependencyGraphChecker}，归属判断与权限校验各实现独立处理。
 * 设计依据见 {@code docs/lab3_dev_plan.md} §3.1。
 */
public interface PersonalTaskDependencyService {

    /**
     * 列出 {@code taskId} 的所有前置任务（直接依赖）；需是该任务所有者。
     */
    List<PersonalDependencyVO> listDependencies(long userId, long taskId);

    /**
     * 添加一条依赖：{@code taskId} 依赖 {@code dependsOnTaskId}。
     * <p>
     * 校验：归属同一用户、自依赖、重复依赖、环依赖。
     *
     * @return 新建依赖边的 ID
     */
    long addDependency(long userId, long taskId, long dependsOnTaskId);

    /**
     * 删除单条依赖；不存在时抛 {@code DEPENDENCY_NOT_FOUND}。
     */
    void removeDependency(long userId, long taskId, long dependsOnTaskId);

    /**
     * DONE 前置校验：若 {@code taskId} 仍有未完成的前置任务，抛 {@code BLOCKED_BY_DEPENDENCY}。
     * 由 {@code TaskService} 在状态变更为 DONE 之前调用。
     */
    void requireAllPredecessorsDone(long taskId);

    /**
     * 删除任务前调用：清理与 {@code taskId} 相关的全部依赖（前置 + 后继边）。
     *
     * @return 受影响计数摘要
     */
    DependencyImpactVO removeAllRelations(long taskId);
}
