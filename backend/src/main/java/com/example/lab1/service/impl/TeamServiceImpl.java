package com.example.lab1.service.impl;

import com.example.lab1.dto.AddTeamMemberRequest;
import com.example.lab1.dto.TeamCreateRequest;
import com.example.lab1.dto.TeamMemberVO;
import com.example.lab1.dto.TeamVO;
import com.example.lab1.dto.UpdateTeamMemberRoleRequest;
import com.example.lab1.service.TeamService;

import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@link TeamService} 实现。
 *
 * <p>TODO: Lab2 — 注入 TeamRepository, TeamMemberRepository,
 * TeamPermissionService, UserRepository，实现各方法。
 */
@Service
public class TeamServiceImpl implements TeamService {

    // TODO: 注入依赖

    @Override
    public List<TeamVO> listTeams(long userId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public long createTeam(long userId, TeamCreateRequest request) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public TeamVO getTeam(long userId, long teamId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public List<TeamMemberVO> listMembers(long userId, long teamId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public void addMember(long userId, long teamId, AddTeamMemberRequest request) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public void updateMemberRole(long userId, long teamId, long targetUserId,
            UpdateTeamMemberRoleRequest request) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }
}
