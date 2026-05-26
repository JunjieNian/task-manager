package com.example.lab1.repository;

import com.example.lab1.entity.TeamActivity;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;

/**
 * 团队活动日志持久化接口，对应 {@code team_activities} 表。
 */
@Repository
public interface TeamActivityRepository extends JpaRepository<TeamActivity, Long> {

    /**
     * 按团队拉取活动日志，按 {@code created_at DESC, id DESC} 稳定排序，
     * 分页参数由调用方（Service）控制（默认 limit=50）。
     */
    List<TeamActivity> findByTeamIdOrderByCreatedAtDescIdDesc(
            Long teamId, Pageable pageable);

    /** 删除指定团队的全部活动日志，团队解散时使用。 */
    @Modifying
    @Query("delete from TeamActivity a where a.teamId = :teamId")
    void deleteAllByTeamId(@Param("teamId") Long teamId);
}
