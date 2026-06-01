package com.example.lab1.repository;

import com.example.lab1.entity.PersonalTaskLog;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 个人任务操作日志持久化接口，对应 {@code personal_task_logs} 表。
 */
@Repository
public interface PersonalTaskLogRepository extends JpaRepository<PersonalTaskLog, Long> {

    /**
     * 按任务与 owner 拉取日志，按 {@code created_at DESC, id DESC} 稳定排序。
     */
    List<PersonalTaskLog> findByTaskIdAndOwnerUserIdOrderByCreatedAtDescIdDesc(
            Long taskId, Long ownerUserId, Pageable pageable);
}
