package com.example.lab1.repository;

import com.example.lab1.entity.Task;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * 任务持久化接口，与 {@code tasks} 表对应。
 * <p>
 * 查询方法均要求携带 {@code userId}，以在数据访问层落实「用户仅能访问本人任务」的隔离前提
 * （最终权限仍以安全层为准）。
 */
@Repository
public interface TaskRepository extends JpaRepository<Task, Long>, JpaSpecificationExecutor<Task> {

    /**
     * 分页查询指定用户下的全部任务。
     *
     * @param userId   所属用户主键，须与当前登录用户一致
     * @param pageable 页码、每页条数及排序
     * @return 当前页任务数据，不会为 {@code null}
     */
    Page<Task> findByUserId(Long userId, Pageable pageable);

    /**
     * 按任务主键与用户主键联合查询，用于详情、更新、删除前的归属校验，防止横向越权。
     *
     * @param id     任务主键
     * @param userId 所属用户主键
     * @return 若存在且归属匹配则非空，否则为空
     */
    Optional<Task> findByIdAndUserId(Long id, Long userId);
}
