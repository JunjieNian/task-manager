package com.example.lab1.service;

import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TeamDependencyVO;

import java.util.List;

/**
 * 团队任务依赖业务接口（Lab3 新增），与 {@code api.md} §Lab3 团队任务依赖 对应。
 * <p>
 * 与 {@link PersonalTaskDependencyService} 形成策略模式；
 * 增量在于「同 team_id 校验」与「读权限放宽到 Member、写权限收紧到 Admin/Owner」。
 * 设计依据见 {@code docs/lab3_dev_plan.md} §3.1。
 */
public interface TeamTaskDependencyService {

    /**
     * 列出 {@code teamId} 团队下 {@code taskId} 的所有前置依赖；需是团队成员。
     */
    List<TeamDependencyVO> listDependencies(long userId, long teamId, long taskId);

    /**
     * 添加一条团队任务依赖（Admin/Owner）。
     * <p>
     * 校验：自依赖、重复依赖、环依赖、跨团队依赖（需同 team_id）。
     *
     * @return 新建依赖边的 ID
     */
    long addDependency(long userId, long teamId, long taskId, long dependsOnTaskId);

    /**
     * 删除单条依赖（Admin/Owner）；不存在时抛 {@code DEPENDENCY_NOT_FOUND}。
     */
    void removeDependency(long userId, long teamId, long taskId, long dependsOnTaskId);

    /**
     * DONE 前置校验：若 {@code taskId} 仍有未完成的前置任务，抛 {@code BLOCKED_BY_DEPENDENCY}。
     * 由 {@code TeamTaskService} 在 PUT 或 PATCH /status 设为 DONE 之前调用。
     */
    void requireAllPredecessorsDone(long teamId, long taskId);

    /**
     * 删除任务前调用：清理与 {@code (teamId, taskId)} 相关的全部依赖。
     *
     * @return 受影响计数摘要
     */
    DependencyImpactVO removeAllRelations(long teamId, long taskId);
}
