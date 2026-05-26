package com.example.lab1.repository;

import com.example.lab1.entity.TeamMember;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

/**
 * 团队成员关系持久化接口，对应 {@code team_members} 表。
 * <p>
 * 权限校验（requireMembership / requireAdmin / requireOwner）通过
 * {@link #findByTeamIdAndUserId} 完成，而非在 Controller 层散落判断。
 */
@Repository
public interface TeamMemberRepository extends JpaRepository<TeamMember, Long> {

    /**
     * 查询指定团队的全部成员记录，用于成员列表接口。
     */
    List<TeamMember> findByTeamId(Long teamId);

    /**
     * 查询指定用户所加入的全部团队关系，用于「我的团队列表」。
     */
    List<TeamMember> findByUserId(Long userId);

    /**
     * 按团队与用户联合查询，用于权限校验与防重复入库。
     *
     * @return 存在且匹配则非空，否则为空
     */
    Optional<TeamMember> findByTeamIdAndUserId(Long teamId, Long userId);

    /** 删除指定团队的全部成员关系，团队解散时使用。 */
    @Modifying
    @Query("delete from TeamMember m where m.teamId = :teamId")
    void deleteAllByTeamId(@Param("teamId") Long teamId);
}
