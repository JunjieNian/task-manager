package com.example.lab1.repository;

import com.example.lab1.entity.Team;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

/**
 * 团队持久化接口，对应 {@code teams} 表。
 * <p>
 * 查询当前用户所在团队时，由 {@code TeamMemberRepository} 先获取 teamId 列表，
 * 再通过 {@link #findAllById} 批量拉取，不在此处增加耦合。
 */
@Repository
public interface TeamRepository extends JpaRepository<Team, Long> {
    // TODO: Lab2 — 如需复杂联合查询，在此添加自定义方法
}
