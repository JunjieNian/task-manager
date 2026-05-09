package com.example.lab1.repository;

import com.example.lab1.entity.PersonalTaskDependency;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * 个人任务依赖持久化接口，对应 {@code personal_task_dependencies} 表。
 */
@Repository
public interface PersonalTaskDependencyRepository
        extends JpaRepository<PersonalTaskDependency, Long> {

    /** 列出 {@code taskId} 直接依赖的所有前置任务边。 */
    List<PersonalTaskDependency> findByTaskId(Long taskId);

    /** 列出依赖 {@code dependsOnTaskId} 的所有后继任务边。 */
    List<PersonalTaskDependency> findByDependsOnTaskId(Long dependsOnTaskId);

    /** 单条边精确查询，用于删除依赖与重复检测。 */
    Optional<PersonalTaskDependency> findByTaskIdAndDependsOnTaskId(
            Long taskId, Long dependsOnTaskId);

    /**
     * 删除与 {@code taskId} 相关的所有依赖（无论作为前置或后继），
     * 在删除任务前由 Service 层显式调用以写活动日志或返回受影响计数。
     */
    @Modifying
    @Query("delete from PersonalTaskDependency d "
            + "where d.taskId = :taskId or d.dependsOnTaskId = :taskId")
    int deleteAllRelationsByTaskId(@Param("taskId") Long taskId);
}
