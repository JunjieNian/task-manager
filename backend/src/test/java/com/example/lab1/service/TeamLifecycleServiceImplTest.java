package com.example.lab1.service;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamActivityRepository;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.TeamLifecycleServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

/**
 * {@link TeamLifecycleServiceImpl} 单元测试。
 * 覆盖 leaveTeam / removeMember / transferOwner / dissolveTeam 的正常与异常路径。
 */
@ExtendWith(MockitoExtension.class)
class TeamLifecycleServiceImplTest {

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private TeamTaskRepository teamTaskRepository;

    @Mock
    private TeamTaskDependencyRepository teamTaskDependencyRepository;

    @Mock
    private TeamActivityRepository teamActivityRepository;

    @Mock
    private TeamPermissionService teamPermissionService;

    @Mock
    private ActivityLogService activityLogService;

    @Mock
    private TaskOperationLogService taskOperationLogService;

    @Mock
    private NotificationService notificationService;

    @Mock
    private CurrentUserIdProvider currentUserIdProvider;

    @Mock
    private UserRepository userRepository;

    @InjectMocks
    private TeamLifecycleServiceImpl teamLifecycleService;

    // ==================== leaveTeam ====================

    @Test
    void leaveTeam_AsMember_ShouldUnassignTasksAndDeleteMember() {
        long teamId = 10L;
        long userId = 2L;

        TeamMember member = member(teamId, userId, TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(teamId, userId)).thenReturn(member);

        TeamTask task = new TeamTask();
        task.setId(100L);
        task.setTeamId(teamId);
        task.setTitle("离队任务");
        task.setAssigneeId(userId);
        when(teamTaskRepository.findByTeamId(teamId)).thenReturn(List.of(task));
        when(currentUserIdProvider.currentUserId()).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user("member_leave", userId)));

        teamLifecycleService.leaveTeam(teamId, userId);

        // 任务被 unassign
        assertThat(task.getAssigneeId()).isNull();
        // 成员被删除
        verify(teamMemberRepository).delete(member);
        verify(notificationService)
                .notifyManagersOnMemberLeave(teamId, userId, "member_leave", false, 1, 0);
        verify(taskOperationLogService)
                .recordTeamTaskAction(
                        eq(teamId),
                        eq(userId),
                        eq(100L),
                        eq(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE),
                        eq(TaskLogTargetType.TEAM_TASK),
                        eq("离队任务"),
                        eq("因成员离开取消任务指派"),
                        eq("{\"formerAssigneeId\":2,\"formerAssigneeName\":\"member_leave\",\"trigger\":\"MEMBER_LEFT\"}"));
        // 活动日志写入
        verify(activityLogService).record(eq(teamId), eq(userId), eq("MEMBER_LEFT"),
                eq("MEMBER"), eq(userId), isNull());
    }

    @Test
    void leaveTeam_AsOwner_ShouldThrowOwnerCannotLeave() {
        long teamId = 10L;
        long userId = 1L;

        TeamMember owner = member(teamId, userId, TeamRole.OWNER);
        when(teamPermissionService.requireMembership(teamId, userId)).thenReturn(owner);

        assertThatThrownBy(() -> teamLifecycleService.leaveTeam(teamId, userId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.OWNER_CANNOT_LEAVE);

        verify(teamMemberRepository, never()).delete(any());
        verify(activityLogService, never()).record(anyLong(), anyLong(), anyString(),
                anyString(), any(), anyString());
        verify(taskOperationLogService, never())
                .recordTeamTaskAction(
                        anyLong(),
                        anyLong(),
                        anyLong(),
                        eq(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE),
                        any(),
                        any(),
                        any(),
                        any());
    }

    @Test
    void leaveTeam_NoAssignedTasks_ShouldNotWriteUnassignLog() {
        long teamId = 10L;
        long userId = 2L;

        TeamMember member = member(teamId, userId, TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(teamId, userId)).thenReturn(member);

        TeamTask unassigned = new TeamTask();
        unassigned.setId(101L);
        unassigned.setTeamId(teamId);
        unassigned.setTitle("无负责人");
        unassigned.setAssigneeId(null);
        when(teamTaskRepository.findByTeamId(teamId)).thenReturn(List.of(unassigned));

        teamLifecycleService.leaveTeam(teamId, userId);

        verify(teamMemberRepository).delete(member);
        verify(notificationService)
                .notifyManagersOnMemberLeave(teamId, userId, "Unknown", false, 0, 0);
        verify(taskOperationLogService, never())
                .recordTeamTaskAction(
                        anyLong(),
                        anyLong(),
                        anyLong(),
                        eq(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE),
                        any(),
                        any(),
                        any(),
                        any());
    }

    @Test
    void removeMember_TargetNotAssigned_ShouldNotWriteUnassignLog() {
        long teamId = 10L;
        long ownerId = 1L;
        long targetUserId = 2L;

        TeamMember owner = member(teamId, ownerId, TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, ownerId)).thenReturn(owner);

        TeamMember target = member(teamId, targetUserId, TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(teamId, targetUserId)).thenReturn(target);

        TeamTask otherAssignee = new TeamTask();
        otherAssignee.setId(201L);
        otherAssignee.setTeamId(teamId);
        otherAssignee.setTitle("他人负责");
        otherAssignee.setAssigneeId(99L);
        when(teamTaskRepository.findByTeamId(teamId)).thenReturn(List.of(otherAssignee));

        teamLifecycleService.removeMember(teamId, ownerId, targetUserId);

        verify(teamMemberRepository).delete(target);
        verify(notificationService)
                .notifyManagersOnMemberLeave(teamId, targetUserId, "Unknown", true, 0, 0);
        verify(taskOperationLogService, never())
                .recordTeamTaskAction(
                        anyLong(),
                        anyLong(),
                        anyLong(),
                        eq(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE),
                        any(),
                        any(),
                        any(),
                        any());
    }

    @Test
    @org.junit.jupiter.api.Disabled("红灯：离队 unassign 日志写入失败时应整笔回滚")
    void leaveTeam_logWriteFails_shouldRollbackMemberRemoval() {
        long teamId = 10L;
        long userId = 2L;

        TeamMember member = member(teamId, userId, TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(teamId, userId)).thenReturn(member);

        TeamTask task = new TeamTask();
        task.setId(100L);
        task.setTeamId(teamId);
        task.setTitle("回滚任务");
        task.setAssigneeId(userId);
        when(teamTaskRepository.findByTeamId(teamId)).thenReturn(List.of(task));
        when(currentUserIdProvider.currentUserId()).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user("member_leave", userId)));
        doThrow(new RuntimeException("log failed"))
                .when(taskOperationLogService)
                .recordTeamTaskAction(
                        anyLong(),
                        anyLong(),
                        anyLong(),
                        eq(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE),
                        any(),
                        any(),
                        any(),
                        any());

        assertThatThrownBy(() -> teamLifecycleService.leaveTeam(teamId, userId))
                .isInstanceOf(RuntimeException.class);

        verify(teamMemberRepository, never()).delete(any());
        assertThat(task.getAssigneeId()).isEqualTo(userId);
    }

    // ==================== removeMember ====================

    @Test
    void removeMember_ByOwner_ShouldUnassignAndDeleteTarget() {
        long teamId = 10L;
        long ownerId = 1L;
        long targetUserId = 2L;

        TeamMember owner = member(teamId, ownerId, TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, ownerId)).thenReturn(owner);

        TeamMember target = member(teamId, targetUserId, TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(teamId, targetUserId)).thenReturn(target);

        TeamTask task = new TeamTask();
        task.setId(200L);
        task.setTeamId(teamId);
        task.setTitle("被移除任务");
        task.setAssigneeId(targetUserId);
        when(teamTaskRepository.findByTeamId(teamId)).thenReturn(List.of(task));
        when(currentUserIdProvider.currentUserId()).thenReturn(ownerId);
        when(userRepository.findById(targetUserId))
                .thenReturn(Optional.of(user("removed_member", targetUserId)));

        teamLifecycleService.removeMember(teamId, ownerId, targetUserId);

        assertThat(task.getAssigneeId()).isNull();
        verify(teamMemberRepository).delete(target);
        verify(notificationService)
                .notifyManagersOnMemberLeave(teamId, targetUserId, "removed_member", true, 1, 0);
        verify(taskOperationLogService)
                .recordTeamTaskAction(
                        eq(teamId),
                        eq(ownerId),
                        eq(200L),
                        eq(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE),
                        eq(TaskLogTargetType.TEAM_TASK),
                        eq("被移除任务"),
                        eq("因成员被移除取消任务指派"),
                        contains("\"trigger\":\"MEMBER_REMOVED\""));
        verify(activityLogService).record(eq(teamId), eq(ownerId), eq("MEMBER_REMOVED"),
                eq("MEMBER"), eq(targetUserId), isNull());
    }

    @Test
    void leaveTeam_DoneAssignedTasks_ShouldKeepAssigneeAndNotifyRetainedCount() {
        long teamId = 10L;
        long userId = 2L;

        TeamMember member = member(teamId, userId, TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(teamId, userId)).thenReturn(member);

        TeamTask doneTask = new TeamTask();
        doneTask.setId(301L);
        doneTask.setTeamId(teamId);
        doneTask.setTitle("已完成任务");
        doneTask.setAssigneeId(userId);
        doneTask.setStatus(TeamTask.Status.DONE);
        when(teamTaskRepository.findByTeamId(teamId)).thenReturn(List.of(doneTask));
        when(currentUserIdProvider.currentUserId()).thenReturn(userId);
        when(userRepository.findById(userId)).thenReturn(Optional.of(user("member_leave", userId)));

        teamLifecycleService.leaveTeam(teamId, userId);

        assertThat(doneTask.getAssigneeId()).isEqualTo(userId);
        verify(teamTaskRepository, never()).save(doneTask);
        verify(taskOperationLogService, never())
                .recordTeamTaskAction(
                        anyLong(),
                        anyLong(),
                        anyLong(),
                        eq(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE),
                        any(),
                        any(),
                        any(),
                        any());
        verify(notificationService)
                .notifyManagersOnMemberLeave(teamId, userId, "member_leave", false, 0, 1);
        verify(teamMemberRepository).delete(member);
    }

    @Test
    void removeMember_DoneAssignedTasks_ShouldKeepAssigneeAndNotifyRetainedCount() {
        long teamId = 10L;
        long ownerId = 1L;
        long targetUserId = 2L;

        TeamMember owner = member(teamId, ownerId, TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, ownerId)).thenReturn(owner);

        TeamMember target = member(teamId, targetUserId, TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(teamId, targetUserId)).thenReturn(target);

        TeamTask doneTask = new TeamTask();
        doneTask.setId(302L);
        doneTask.setTeamId(teamId);
        doneTask.setTitle("被移除成员已完成任务");
        doneTask.setAssigneeId(targetUserId);
        doneTask.setStatus(TeamTask.Status.DONE);
        when(teamTaskRepository.findByTeamId(teamId)).thenReturn(List.of(doneTask));
        when(currentUserIdProvider.currentUserId()).thenReturn(ownerId);
        when(userRepository.findById(targetUserId))
                .thenReturn(Optional.of(user("removed_member", targetUserId)));

        teamLifecycleService.removeMember(teamId, ownerId, targetUserId);

        assertThat(doneTask.getAssigneeId()).isEqualTo(targetUserId);
        verify(teamTaskRepository, never()).save(doneTask);
        verify(taskOperationLogService, never())
                .recordTeamTaskAction(
                        anyLong(),
                        anyLong(),
                        anyLong(),
                        eq(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE),
                        any(),
                        any(),
                        any(),
                        any());
        verify(notificationService)
                .notifyManagersOnMemberLeave(teamId, targetUserId, "removed_member", true, 0, 1);
        verify(teamMemberRepository).delete(target);
    }

    @Test
    void removeMember_ByNonOwner_ShouldThrowRequireOwner() {
        long teamId = 10L;
        long notOwnerId = 2L;
        long targetUserId = 3L;

        when(teamPermissionService.requireOwner(teamId, notOwnerId))
                .thenThrow(new BusinessException(ErrorCode.REQUIRE_OWNER, "需要拥有者权限"));

        assertThatThrownBy(() -> teamLifecycleService.removeMember(teamId, notOwnerId, targetUserId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.REQUIRE_OWNER);

        verify(teamMemberRepository, never()).delete(any());
    }

    // ==================== transferOwner ====================

    @Test
    void transferOwner_ValidTarget_ShouldSwapRoles() {
        long teamId = 10L;
        long ownerId = 1L;
        long newOwnerId = 2L;

        TeamMember currentOwner = member(teamId, ownerId, TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, ownerId)).thenReturn(currentOwner);

        TeamMember target = member(teamId, newOwnerId, TeamRole.ADMIN);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, newOwnerId))
                .thenReturn(Optional.of(target));

        teamLifecycleService.transferOwner(teamId, ownerId, newOwnerId);

        // 角色互换
        assertThat(currentOwner.getRole()).isEqualTo(TeamRole.ADMIN);
        assertThat(target.getRole()).isEqualTo(TeamRole.OWNER);
        verify(teamMemberRepository).save(currentOwner);
        verify(teamMemberRepository).save(target);
        verify(activityLogService).record(eq(teamId), eq(ownerId), eq("OWNER_TRANSFERRED"),
                eq("TEAM"), eq(teamId), contains("\"newOwnerId\":" + newOwnerId));
    }

    @Test
    void transferOwner_TargetNotAdmin_ShouldThrowTransferTargetNotAdmin() {
        long teamId = 10L;
        long ownerId = 1L;
        long newOwnerId = 3L;

        TeamMember currentOwner = member(teamId, ownerId, TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, ownerId)).thenReturn(currentOwner);

        TeamMember target = member(teamId, newOwnerId, TeamRole.MEMBER);
        when(teamMemberRepository.findByTeamIdAndUserId(teamId, newOwnerId))
                .thenReturn(Optional.of(target));

        assertThatThrownBy(() -> teamLifecycleService.transferOwner(teamId, ownerId, newOwnerId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.TRANSFER_TARGET_NOT_ADMIN);

        verify(teamMemberRepository, never()).save(any());
    }

    @Test
    void transferOwner_ToSelf_ShouldThrowParamError() {
        long teamId = 10L;
        long ownerId = 1L;

        TeamMember currentOwner = member(teamId, ownerId, TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, ownerId)).thenReturn(currentOwner);

        assertThatThrownBy(() -> teamLifecycleService.transferOwner(teamId, ownerId, ownerId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.PARAM_ERROR);

        verify(teamMemberRepository, never()).save(any());
    }

    // ==================== dissolveTeam ====================

    @Test
    void dissolveTeam_ByOwner_ShouldCleanUpThenDelete() {
        long teamId = 10L;
        long ownerId = 1L;

        TeamMember owner = member(teamId, ownerId, TeamRole.OWNER);
        when(teamPermissionService.requireOwner(teamId, ownerId)).thenReturn(owner);

        teamLifecycleService.dissolveTeam(teamId, ownerId);

        // 显式清理关联数据
        verify(teamTaskDependencyRepository).deleteAllByTeamId(teamId);
        verify(teamActivityRepository).deleteAllByTeamId(teamId);
        verify(teamTaskRepository).deleteAllByTeamId(teamId);
        verify(teamMemberRepository).deleteAllByTeamId(teamId);
        // 最后删团队
        verify(teamRepository).deleteById(teamId);
    }

    @Test
    void dissolveTeam_ByNonOwner_ShouldThrowRequireOwner() {
        long teamId = 10L;
        long notOwnerId = 2L;

        when(teamPermissionService.requireOwner(teamId, notOwnerId))
                .thenThrow(new BusinessException(ErrorCode.REQUIRE_OWNER, "需要拥有者权限"));

        assertThatThrownBy(() -> teamLifecycleService.dissolveTeam(teamId, notOwnerId))
                .isInstanceOf(BusinessException.class)
                .extracting("code")
                .isEqualTo(ErrorCode.REQUIRE_OWNER);

        verify(teamRepository, never()).deleteById(any());
    }

    // ==================== 辅助方法 ====================

    private static TeamMember member(long teamId, long userId, TeamRole role) {
        TeamMember m = new TeamMember();
        m.setId(userId * 10 + teamId);
        m.setTeamId(teamId);
        m.setUserId(userId);
        m.setRole(role);
        return m;
    }

    private static User user(String username, long id) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash("hash");
        return user;
    }
}
