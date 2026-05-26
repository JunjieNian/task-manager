package com.example.lab1.repository;

import com.example.lab1.entity.TeamTask;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 团队任务持久化接口，对应 {@code team_tasks} 表。
 */
@Repository
public interface TeamTaskRepository extends JpaRepository<TeamTask, Long> {

    /**
     * 查询指定团队下的全部任务，用于团队任务列表接口。
     */
    List<TeamTask> findByTeamId(Long teamId);

    /**
     * 查询指定团队下的全部任务，按截止时间升序、主键升序（稳定排序，便于与前端约定一致）。
     */
    List<TeamTask> findByTeamIdOrderByDueAtAscIdAsc(Long teamId);

    /**
     * 按任务主键与团队主键联合查询，操作前用于归属校验，防止跨团队越权。
     */
    Optional<TeamTask> findByIdAndTeamId(Long id, Long teamId);

    /**
     * 查询分配给指定用户的全部团队任务，用于「我的任务」聚合视图。
     */
    List<TeamTask> findByAssigneeId(Long assigneeId);

    /**
     * 同 {@link #findByAssigneeId(Long)}，按截止时间升序、主键升序，与团队内列表排序约定一致。
     */
    List<TeamTask> findByAssigneeIdOrderByDueAtAscIdAsc(Long assigneeId);

    /** 删除指定团队的全部任务，团队解散时使用。 */
    @Modifying
    @Query("delete from TeamTask t where t.teamId = :teamId")
    void deleteAllByTeamId(@Param("teamId") Long teamId);
}
