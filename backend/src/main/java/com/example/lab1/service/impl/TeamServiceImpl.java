package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.AddTeamMemberRequest;
import com.example.lab1.dto.TeamCreateRequest;
import com.example.lab1.dto.TeamMemberVO;
import com.example.lab1.dto.TeamVO;
import com.example.lab1.dto.UpdateTeamMemberRoleRequest;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.service.TeamLifecycleService;
import com.example.lab1.service.TeamPermissionService;
import com.example.lab1.service.TeamService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.stream.Collectors;

/**
 * {@link TeamService} 实现——团队创建、查询及成员管理。
 *
 * <p>依赖 {@link TeamPermissionService} 进行权限校验，
 * 本类专注于业务流程编排。</p>
 */
@Service
public class TeamServiceImpl implements TeamService {

    @Autowired
    private TeamRepository teamRepository;

    @Autowired
    private TeamMemberRepository teamMemberRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private TeamTaskRepository teamTaskRepository;

    @Autowired
    private TeamPermissionService teamPermissionService;

    @Autowired
    private TeamLifecycleService teamLifecycleService;   // Lab3 新增：成员移除统一入口

    // ==================== 团队列表与创建 ====================

    @Override
    public List<TeamVO> listTeams(long userId) {
        List<TeamMember> memberships = teamMemberRepository.findByUserId(userId);
        if (memberships.isEmpty()) {
            return List.of();
        }
        java.util.Map<Long, TeamRole> roleMap = memberships.stream()
                .collect(Collectors.toMap(TeamMember::getTeamId, TeamMember::getRole));

        List<Long> teamIds = new java.util.ArrayList<>(roleMap.keySet());
        List<Team> teams = teamRepository.findAllById(teamIds);
        return teams.stream()
                .map(team -> {
                    TeamVO vo = TeamVO.fromEntity(team);
                    vo.setCurrentUserRole(roleMap.get(team.getId()));
                    vo.setMemberCount(teamMemberRepository.findByTeamId(team.getId()).size());
                    vo.setTaskCount(teamTaskRepository.findByTeamId(team.getId()).size());
                    return vo;
                })
                .collect(Collectors.toList());
    }

    @Transactional
    @Override
    public long createTeam(long userId, TeamCreateRequest request) {
        Team team = new Team();
        team.setName(request.getName());
        team = teamRepository.save(team);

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
        TeamMember membership = teamPermissionService.requireMembership(teamId, userId);

        Team team = teamRepository.findById(teamId)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.TEAM_NOT_FOUND,
                        "团队不存在"));

        TeamVO vo = TeamVO.fromEntity(team);
        vo.setCurrentUserRole(membership.getRole());
        return vo;
    }

    // ==================== 成员列表 ====================
    @Override
    public List<TeamMemberVO> listMembers(long userId, long teamId) {
        teamPermissionService.requireMembership(teamId, userId);

        List<TeamMember> members = teamMemberRepository.findByTeamId(teamId);
        return members.stream()
                .map(member -> {
                    TeamMemberVO vo = TeamMemberVO.fromEntity(member);
                    userRepository.findById(member.getUserId())
                            .ifPresent(user -> vo.setUsername(user.getUsername()));
                    return vo;
                })
                .collect(Collectors.toList());
    }

    // ==================== 添加成员 ====================
    @Override
    public void addMember(long userId, long teamId, AddTeamMemberRequest request) {
        teamPermissionService.requireOwner(teamId, userId);

        Long targetUserId = request.getUserId();
        if (targetUserId == null && request.getUsername() != null && !request.getUsername().isBlank()) {
            targetUserId = userRepository.findByUsername(request.getUsername().trim())
                    .orElseThrow(() -> new BusinessException(ErrorCode.PARAM_ERROR, "用户名不存在"))
                    .getId();
        }
        if (targetUserId == null) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "请提供用户 ID 或用户名");
        }

        TeamRole role = request.getRole() != null ? request.getRole() : TeamRole.MEMBER;

        if (role == TeamRole.OWNER) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "不能直接添加拥有者");
        }

        userRepository.findById(targetUserId)
                .orElseThrow(() -> new BusinessException(ErrorCode.PARAM_ERROR, "用户不存在"));

        final Long finalTargetUserId = targetUserId;
        teamMemberRepository.findByTeamIdAndUserId(teamId, targetUserId)
                .ifPresent(existing -> {
                    throw new BusinessException(ErrorCode.ALREADY_MEMBER, "该用户已是团队成员");
                });

        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(finalTargetUserId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    // ==================== 修改成员角色 ====================
    @Override
    public void updateMemberRole(long userId, long teamId, long targetUserId,
                                 UpdateTeamMemberRoleRequest request) {
        teamPermissionService.requireOwner(teamId, userId);

        if (userId == targetUserId) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "不能修改自己的角色");
        }

        if (request.getRole() == TeamRole.OWNER) {
            throw new BusinessException(ErrorCode.PARAM_ERROR, "不能将成员设为拥有者");
        }

        TeamMember targetMember = teamMemberRepository
                .findByTeamIdAndUserId(teamId, targetUserId)
                .orElseThrow(() -> new BusinessException(
                        ErrorCode.NOT_TEAM_MEMBER, "目标用户不是团队成员"));

        targetMember.setRole(request.getRole());
        teamMemberRepository.save(targetMember);
    }

    // ==================== 移除成员（Lab3：委托给生命周期服务） ====================
    @Override
    public void removeMember(long userId, long teamId, long targetUserId) {
        // 统一委托给 TeamLifecycleService，确保 unassign + 活动日志等副作用一致
        teamLifecycleService.removeMember(teamId, userId, targetUserId);
    }
}