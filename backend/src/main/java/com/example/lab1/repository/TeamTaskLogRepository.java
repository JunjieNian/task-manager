package com.example.lab1.repository;

import com.example.lab1.entity.TeamTaskLog;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

/**
 * 团队任务操作日志持久化接口，对应 {@code team_task_logs} 表。
 */
@Repository
public interface TeamTaskLogRepository extends JpaRepository<TeamTaskLog, Long> {

    /**
     * 按团队 + 任务拉取日志，按 {@code created_at DESC, id DESC} 稳定排序。
     */
    List<TeamTaskLog> findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
            Long teamId, Long taskId, Pageable pageable);
}
