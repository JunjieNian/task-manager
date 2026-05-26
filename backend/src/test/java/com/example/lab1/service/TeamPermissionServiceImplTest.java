package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.Optional;

/** {@link TeamPermissionServiceImpl} 单元测试（并行开发期不依赖数据库）。 */
@ExtendWith(MockitoExtension.class)
class TeamPermissionServiceImplTest {

    private static final long TEAM_ID = 10L;
    private static final long USER_ID = 20L;
    private static final long TASK_ID = 30L;

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private TeamTaskRepository teamTaskRepository;

    @InjectMocks
    private TeamPermissionServiceImpl teamPermissionService;

    @Test
    void requireMembership_member_ok_returnsRecord() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        TeamMember m = member(TeamRole.MEMBER);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.of(m));

        TeamMember got = teamPermissionService.requireMembership(TEAM_ID, USER_ID);
        assertEquals(USER_ID, got.getUserId());
        assertEquals(TeamRole.MEMBER, got.getRole());
    }

    @Test
    void requireMembership_teamNotFound_throws60401() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(false);

        BusinessException ex =
                assertThrows(
                        BusinessException.class, () -> teamPermissionService.requireMembership(TEAM_ID, USER_ID));
        assertEquals(ErrorCode.TEAM_NOT_FOUND, ex.getCode());
    }

    @Test
    void requireMembership_notMember_throws60301() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class, () -> teamPermissionService.requireMembership(TEAM_ID, USER_ID));
        assertEquals(ErrorCode.NOT_TEAM_MEMBER, ex.getCode());
    }

    @Test
    void requireAdmin_notMember_throws60301_beforeRoleCheck() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class, () -> teamPermissionService.requireAdmin(TEAM_ID, USER_ID));
        assertEquals(ErrorCode.NOT_TEAM_MEMBER, ex.getCode());
    }

    @Test
    void requireAdmin_member_throws60302() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        TeamMember m = member(TeamRole.MEMBER);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.of(m));

        BusinessException ex =
                assertThrows(
                        BusinessException.class, () -> teamPermissionService.requireAdmin(TEAM_ID, USER_ID));
        assertEquals(ErrorCode.REQUIRE_ADMIN, ex.getCode());
    }

    @Test
    void requireAdmin_owner_ok() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        TeamMember m = member(TeamRole.OWNER);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.of(m));

        TeamMember got = teamPermissionService.requireAdmin(TEAM_ID, USER_ID);
        assertEquals(TeamRole.OWNER, got.getRole());
    }

    @Test
    void requireAdmin_admin_ok() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        TeamMember m = member(TeamRole.ADMIN);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.of(m));

        TeamMember got = teamPermissionService.requireAdmin(TEAM_ID, USER_ID);
        assertEquals(TeamRole.ADMIN, got.getRole());
    }

    @Test
    void requireOwner_admin_throws60303() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        TeamMember m = member(TeamRole.ADMIN);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.of(m));

        BusinessException ex =
                assertThrows(
                        BusinessException.class, () -> teamPermissionService.requireOwner(TEAM_ID, USER_ID));
        assertEquals(ErrorCode.REQUIRE_OWNER, ex.getCode());
    }

    @Test
    void requireOwner_owner_ok() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        TeamMember m = member(TeamRole.OWNER);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.of(m));

        TeamMember got = teamPermissionService.requireOwner(TEAM_ID, USER_ID);
        assertEquals(TeamRole.OWNER, got.getRole());
    }

    @Test
    void requireOwner_notMember_throws60301() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class, () -> teamPermissionService.requireOwner(TEAM_ID, USER_ID));
        assertEquals(ErrorCode.NOT_TEAM_MEMBER, ex.getCode());
    }

    @Test
    void requireOwner_member_throws60303() {
        when(teamRepository.existsById(TEAM_ID)).thenReturn(true);
        TeamMember m = member(TeamRole.MEMBER);
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, USER_ID)).thenReturn(Optional.of(m));

        BusinessException ex =
                assertThrows(
                        BusinessException.class, () -> teamPermissionService.requireOwner(TEAM_ID, USER_ID));
        assertEquals(ErrorCode.REQUIRE_OWNER, ex.getCode());
    }

    @Test
    void requireTaskAssignee_assigneeMatches_ok() {
        TeamTask task = new TeamTask();
        task.setAssigneeId(USER_ID);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

        assertDoesNotThrow(() -> teamPermissionService.requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID));
    }

    @Test
    void requireTaskAssignee_assigneeNull_throws60304() {
        TeamTask task = new TeamTask();
        task.setAssigneeId(null);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamPermissionService.requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID));
        assertEquals(ErrorCode.NOT_TASK_ASSIGNEE, ex.getCode());
    }

    @Test
    void requireTaskAssignee_wrongAssignee_throws60304() {
        TeamTask task = new TeamTask();
        task.setAssigneeId(999L);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamPermissionService.requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID));
        assertEquals(ErrorCode.NOT_TASK_ASSIGNEE, ex.getCode());
    }

    @Test
    void requireTaskAssignee_taskMissing_throws60402() {
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamPermissionService.requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID));
        assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
    }

    private static TeamMember member(TeamRole role) {
        TeamMember m = new TeamMember();
        m.setTeamId(TEAM_ID);
        m.setUserId(USER_ID);
        m.setRole(role);
        return m;
    }
}
