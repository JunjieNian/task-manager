package com.example.lab1.service;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.AddTeamMemberRequest;
import com.example.lab1.dto.TeamCreateRequest;
import com.example.lab1.dto.UpdateTeamMemberRoleRequest;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.service.impl.TeamServiceImpl;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TeamServiceImplTest {

    @InjectMocks
    private TeamServiceImpl teamService;

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TeamPermissionService teamPermissionService;

    // 新增：Lab3 引入的依赖，避免 @InjectMocks 注入失败
    @Mock
    private TeamLifecycleService teamLifecycleService;

    // ---------- createTeam ----------

    @Test
    void createTeam_ShouldSaveTeamAndInsertOwnerMember() {
        long userId = 1L;
        TeamCreateRequest request = new TeamCreateRequest();
        request.setName("Test Team");

        Team savedTeam = new Team();
        savedTeam.setId(10L);
        savedTeam.setName("Test Team");

        when(teamRepository.save(any(Team.class))).thenReturn(savedTeam);
        when(teamMemberRepository.save(any(TeamMember.class))).thenAnswer(inv -> inv.getArgument(0));

        long teamId = teamService.createTeam(userId, request);

        assertThat(teamId).isEqualTo(10L);

        ArgumentCaptor<Team> teamCaptor = ArgumentCaptor.forClass(Team.class);
        verify(teamRepository).save(teamCaptor.capture());
        assertThat(teamCaptor.getValue().getName()).isEqualTo("Test Team");

        ArgumentCaptor<TeamMember> memberCaptor = ArgumentCaptor.forClass(TeamMember.class);
        verify(teamMemberRepository).save(memberCaptor.capture());
        TeamMember insertedMember = memberCaptor.getValue();
        assertThat(insertedMember.getTeamId()).isEqualTo(10L);
        assertThat(insertedMember.getUserId()).isEqualTo(userId);
        assertThat(insertedMember.getRole()).isEqualTo(TeamRole.OWNER);
    }

    // ---------- addMember ----------

    @Test
    void addMember_WhenNotOwner_ShouldThrowRequireOwner() {
        long userId = 1L;
        long teamId = 10L;
        AddTeamMemberRequest request = new AddTeamMemberRequest();
        request.setUserId(2L);
        request.setRole(TeamRole.MEMBER);

        when(teamPermissionService.requireOwner(teamId, userId))
                .thenThrow(new BusinessException(ErrorCode.REQUIRE_OWNER, "需要拥有者权限"));

        assertThatThrownBy(() -> teamService.addMember(userId, teamId, request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.REQUIRE_OWNER);

        verify(teamMemberRepository, never()).save(any());
    }

    @Test
    void addMember_WhenTargetAlreadyMember_ShouldThrowAlreadyMember() {
        long userId = 1L;
        long teamId = 10L;
        long targetUserId = 2L;

        AddTeamMemberRequest request = new AddTeamMemberRequest();
        request.setUserId(targetUserId);
        request.setRole(TeamRole.MEMBER);

        TeamMember ownerRecord = new TeamMember();
        ownerRecord.setTeamId(teamId);
        ownerRecord.setUserId(userId);
        ownerRecord.setRole(TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, userId)).thenReturn(ownerRecord);

        User targetUser = new User();
        targetUser.setId(targetUserId);
        targetUser.setUsername("target");
        when(userRepository.findById(targetUserId)).thenReturn(Optional.of(targetUser));

        TeamMember existing = new TeamMember();
        existing.setTeamId(teamId);
        existing.setUserId(targetUserId);
        existing.setRole(TeamRole.MEMBER);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, targetUserId))
                .thenReturn(Optional.of(existing));

        assertThatThrownBy(() -> teamService.addMember(userId, teamId, request))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.ALREADY_MEMBER);

        verify(teamMemberRepository, never()).save(any());
    }

    // ---------- updateMemberRole ----------

    @Test
    void updateMemberRole_OwnerDowngradeAdminToMember_ShouldSucceed() {
        long userId = 1L;        // owner
        long teamId = 10L;
        long targetUserId = 2L;  // admin

        UpdateTeamMemberRoleRequest request = new UpdateTeamMemberRoleRequest();
        request.setRole(TeamRole.MEMBER);

        TeamMember ownerRecord = new TeamMember();
        ownerRecord.setTeamId(teamId);
        ownerRecord.setUserId(userId);
        ownerRecord.setRole(TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, userId)).thenReturn(ownerRecord);

        TeamMember target = new TeamMember();
        target.setTeamId(teamId);
        target.setUserId(targetUserId);
        target.setRole(TeamRole.ADMIN);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, targetUserId))
                .thenReturn(Optional.of(target));

        when(teamMemberRepository.save(any(TeamMember.class))).thenAnswer(inv -> inv.getArgument(0));

        teamService.updateMemberRole(userId, teamId, targetUserId, request);

        assertThat(target.getRole()).isEqualTo(TeamRole.MEMBER);
        verify(teamMemberRepository).save(target);
    }

    // ---------- getTeam ----------

    @Test
    void getTeam_WhenNotMember_ShouldThrowNotTeamMember() {
        long userId = 1L;
        long teamId = 10L;

        when(teamPermissionService.requireMembership(teamId, userId))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        assertThatThrownBy(() -> teamService.getTeam(userId, teamId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.NOT_TEAM_MEMBER);

        verify(teamRepository, never()).findById(any());
    }

    @Test
    void getTeam_WhenTeamNotFound_ShouldThrowTeamNotFound() {
        long userId = 1L;
        long teamId = 10L;

        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        when(teamPermissionService.requireMembership(teamId, userId)).thenReturn(member);

        when(teamRepository.findById(teamId)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> teamService.getTeam(userId, teamId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.TEAM_NOT_FOUND);
    }
}