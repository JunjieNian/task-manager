package com.example.lab1.repository;

import com.example.lab1.entity.TeamTaskDependency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 团队任务依赖持久化接口，对应 {@code team_task_dependencies} 表。
 */
@Repository
public interface TeamTaskDependencyRepository
        extends JpaRepository<TeamTaskDependency, Long> {

    /** 列出 {@code teamId} 团队内 {@code taskId} 的所有前置依赖边。 */
    List<TeamTaskDependency> findByTeamIdAndTaskId(Long teamId, Long taskId);

    /** 列出 {@code teamId} 团队内依赖 {@code dependsOnTaskId} 的所有后继边。 */
    List<TeamTaskDependency> findByTeamIdAndDependsOnTaskId(
            Long teamId, Long dependsOnTaskId);

    /** 列出 {@code teamId} 团队内的全部依赖边，供 DAG 构图用。 */
    List<TeamTaskDependency> findByTeamId(Long teamId);

    /** 单条边精确查询，用于删除依赖与重复检测。 */
    Optional<TeamTaskDependency> findByTeamIdAndTaskIdAndDependsOnTaskId(
            Long teamId, Long taskId, Long dependsOnTaskId);

    /** 删除指定团队的全部依赖边，团队解散时使用。 */
    @Modifying
    @Query("delete from TeamTaskDependency d where d.teamId = :teamId")
    void deleteAllByTeamId(@Param("teamId") Long teamId);

    /**
     * 删除与 {@code taskId} 相关的所有依赖（无论作为前置或后继），
     * 在删除任务前由 Service 层显式调用以写活动日志或返回受影响计数。
     */
    @Modifying
    @Query("delete from TeamTaskDependency d "
            + "where d.teamId = :teamId "
            + "and (d.taskId = :taskId or d.dependsOnTaskId = :taskId)")
    int deleteAllRelationsByTaskId(
            @Param("teamId") Long teamId, @Param("taskId") Long taskId);
}
