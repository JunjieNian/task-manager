package com.example.lab1.service.impl;

import com.example.lab1.dto.TeamCreateRequest;
import com.example.lab1.dto.TeamVO;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.service.TeamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link TeamService} 实现——团队创建、查询及成员管理。
 *
 * <p>依赖 {@link TeamPermissionServiceImpl} 进行权限校验，
 * 本类专注于业务流程编排。</p>
 */
@Service
public class TeamServiceImpl implements TeamService {

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    // 其余方法所需的依赖（UserRepository、TeamPermissionService）后续注入
    // @Autowired
    // private UserRepository userRepository;

    // @Autowired
    // private TeamPermissionService teamPermissionService;

    /**
     * 获取当前用户所在的所有团队。
     *
     * @param userId 当前用户 ID
     * @return 团队视图列表，若无团队则返回空列表
     */
    @Override
    public List<TeamVO> listTeams(long userId) {
        // 1. 查询用户的所有成员关系
        List<TeamMember> memberships = teamMemberRepository.findByUserId(userId);
        // 2. 提取团队 ID 列表
        List<Long> teamIds = memberships.stream()
                .map(TeamMember::getTeamId)
                .collect(Collectors.toList());
        if (teamIds.isEmpty()) {
            return List.of();
        }
        // 3. 批量查询团队实体
        List<Team> teams = teamRepository.findAllById(teamIds);
        // 4. 转换为 VO 返回
        return teams.stream()
                .map(TeamVO::fromEntity)
                .collect(Collectors.toList());
    }

    /**
     * 创建新团队，并将创建者添加为 OWNER。
     *
     * @param userId  创建者用户 ID
     * @param request 包含团队名称的请求体（由控制器校验非空及长度）
     * @return 新创建的团队 ID
     */
    @Transactional
    @Override
    public long createTeam(long userId, TeamCreateRequest request) {
        // 1. 保存团队
        Team team = new Team();
        team.setName(request.getName());
        team = teamRepository.save(team);

        // 2. 插入创建者为 OWNER
        TeamMember member = new TeamMember();
        member.setTeamId(team.getId());
        member.setUserId(userId);
        member.setRole(TeamRole.OWNER);
        teamMemberRepository.save(member);

        return team.getId();
    }

    // ==================== 团队详情 ====================
    @Override
    public TeamVO getTeam(long userId, long teamId) {
        // 1. 校验是否为团队成员（非成员会抛异常）
        teamPermissionService.requireMembership(teamId, userId);

        // 2. 查询团队，不存在则抛 TEAM_NOT_FOUND
        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.TEAM_NOT_FOUND,
                        "团队不存在"));

        // 3. 转换为 VO 返回
        return TeamVO.fromEntity(team);
    }

    @Override
    public List<com.example.lab1.dto.TeamMemberVO> listMembers(long userId, long teamId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public void addMember(long userId, long teamId, com.example.lab1.dto.AddTeamMemberRequest request) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public void updateMemberRole(long userId, long teamId, long targetUserId,
            com.example.lab1.dto.UpdateTeamMemberRoleRequest request) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }
}