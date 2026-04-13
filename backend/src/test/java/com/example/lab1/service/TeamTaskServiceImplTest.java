package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.impl.TeamTaskServiceImpl;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** {@link TeamTaskServiceImpl} 单元测试（Mock 仓储与权限，不连库）。 */
@ExtendWith(MockitoExtension.class)
class TeamTaskServiceImplTest {

    private static final long USER_ID = 1L;
    private static final long TEAM_ID = 100L;
    private static final long TASK_ID = 50L;

    @Mock
    private TeamTaskRepository teamTaskRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private TeamPermissionService teamPermissionService;

    @InjectMocks
    private TeamTaskServiceImpl teamTaskService;

    @Test
    void listTasks_member_seesMappedVos() {
        TeamMember membership = new TeamMember();
        membership.setRole(TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(membership);

        TeamTask t1 = sampleTask(1L, "A");
        TeamTask t2 = sampleTask(2L, "B");
        when(teamTaskRepository.findByTeamId(TEAM_ID)).thenReturn(List.of(t1, t2));

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertEquals(2, list.size());
        assertEquals("A", list.get(0).getTitle());
        assertEquals("B", list.get(1).getTitle());
        verify(teamPermissionService).requireMembership(TEAM_ID, USER_ID);
        verify(teamTaskRepository).findByTeamId(TEAM_ID);
    }

    @Test
    void listTasks_noTasks_returnsEmptyList() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        when(teamTaskRepository.findByTeamId(TEAM_ID)).thenReturn(List.of());

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertTrue(list.isEmpty());
    }

    @Test
    void listTasks_notMember_doesNotQueryTasks() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.listTasks(USER_ID, TEAM_ID));

        verify(teamTaskRepository, never()).findByTeamId(anyLong());
    }

    @Test
    void getTask_member_returnsVo() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask task = sampleTask(TASK_ID, "详情");
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

        TeamTaskVO vo = teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID);

        assertEquals(TASK_ID, vo.getId());
        assertEquals("详情", vo.getTitle());
        verify(teamTaskRepository).findByIdAndTeamId(TASK_ID, TEAM_ID);
    }

    @Test
    void getTask_notFound_throwsTeamTaskNotFound() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID));

        assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        assertEquals("团队任务不存在", ex.getMessage());
    }

    @Test
    void getTask_notMember_doesNotQueryTask() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID));

        verify(teamTaskRepository, never()).findByIdAndTeamId(anyLong(), anyLong());
    }

    @Test
    void createTask_admin_persistsAndReturnsId() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(teamTaskRepository.save(any(TeamTask.class)))
                .thenAnswer(
                        inv -> {
                            TeamTask t = inv.getArgument(0);
                            t.setId(200L);
                            return t;
                        });

        long id = teamTaskService.createTask(USER_ID, TEAM_ID, sampleRequest(null));

        assertEquals(200L, id);
        verify(teamMemberRepository, never()).findByTeamIdAndUserId(anyLong(), anyLong());
        verify(teamTaskRepository).save(any(TeamTask.class));
    }

    @Test
    void createTask_withAssignee_checksTeamMembership() {
        long assigneeUserId = 5L;
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, assigneeUserId))
                .thenReturn(Optional.of(new TeamMember()));
        when(teamTaskRepository.save(any(TeamTask.class)))
                .thenAnswer(
                        inv -> {
                            TeamTask t = inv.getArgument(0);
                            t.setId(201L);
                            return t;
                        });

        TeamTaskRequest req = sampleRequest(assigneeUserId);
        long id = teamTaskService.createTask(USER_ID, TEAM_ID, req);

        assertEquals(201L, id);
        verify(teamMemberRepository).findByTeamIdAndUserId(TEAM_ID, assigneeUserId);
    }

    @Test
    void createTask_assigneeNotInTeam_throws() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 99L)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.createTask(USER_ID, TEAM_ID, sampleRequest(99L)));

        assertEquals(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, ex.getCode());
        verify(teamTaskRepository, never()).save(any(TeamTask.class));
    }

    @Test
    void createTask_notAdmin_throwsBeforeSave() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.createTask(USER_ID, TEAM_ID, sampleRequest(null)));

        verify(teamTaskRepository, never()).save(any(TeamTask.class));
    }

    @Test
    void updateTask_admin_updatesAndSaves() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        TeamTask existing = sampleTask(TASK_ID, "旧标题");
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
        when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

        TeamTaskRequest req = sampleRequest(null);
        req.setTitle("新标题");
        req.setStatus(TeamTask.Status.IN_PROGRESS);

        teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

        assertEquals("新标题", existing.getTitle());
        assertEquals(TeamTask.Status.IN_PROGRESS, existing.getStatus());
        verify(teamTaskRepository).save(existing);
    }

    @Test
    void updateTask_withAssignee_checksTeamMembership() {
        long assigneeUserId = 5L;
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        TeamTask existing = sampleTask(TASK_ID, "旧标题");
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, assigneeUserId))
                .thenReturn(Optional.of(new TeamMember()));
        when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

        TeamTaskRequest req = sampleRequest(assigneeUserId);
        req.setTitle("新标题");

        teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

        assertEquals(assigneeUserId, existing.getAssigneeId());
        verify(teamMemberRepository).findByTeamIdAndUserId(TEAM_ID, assigneeUserId);
        verify(teamTaskRepository).save(existing);
    }

    @Test
    void updateTask_assigneeNotInTeam_throwsAndDoesNotSave() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 99L)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, sampleRequest(99L)));

        assertEquals(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, ex.getCode());
        verify(teamTaskRepository, never()).findByIdAndTeamId(anyLong(), anyLong());
        verify(teamTaskRepository, never()).save(any(TeamTask.class));
    }

    @Test
    void updateTask_notAdmin_doesNotQueryOrSave() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, sampleRequest(null)));

        verify(teamTaskRepository, never()).findByIdAndTeamId(anyLong(), anyLong());
        verify(teamTaskRepository, never()).save(any(TeamTask.class));
    }

    @Test
    void updateTask_notFound_throws() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, sampleRequest(null)));

        assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
    }

    @Test
    void deleteTask_admin_deletes() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        TeamTask existing = sampleTask(TASK_ID, "待删");
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));

        teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID);

        verify(teamTaskRepository).delete(existing);
    }

    @Test
    void deleteTask_notAdmin_doesNotQueryOrDelete() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID));

        verify(teamTaskRepository, never()).findByIdAndTeamId(anyLong(), anyLong());
        verify(teamTaskRepository, never()).delete(any(TeamTask.class));
    }

    @Test
    void deleteTask_notFound_throws() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID));

        verify(teamTaskRepository, never()).delete(any(TeamTask.class));
    }

    @Test
    void patchStatus_assignee_updatesStatusOnly() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        doNothing()
                .when(teamPermissionService)
                .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);

        TeamTask task = sampleTask(TASK_ID, "标题不变");
        task.setAssigneeId(USER_ID);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
        when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
        req.setStatus(TeamTask.Status.IN_PROGRESS);

        teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

        assertEquals(TeamTask.Status.IN_PROGRESS, task.getStatus());
        assertEquals("标题不变", task.getTitle());
        verify(teamPermissionService).requireMembership(TEAM_ID, USER_ID);
        verify(teamPermissionService).requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);
        verify(teamTaskRepository).save(task);
    }

    @Test
    void patchStatus_notMember_doesNotCallAssigneeCheck() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
        req.setStatus(TeamTask.Status.DONE);

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req));

        verify(teamPermissionService, never())
                .requireTaskAssignee(anyLong(), anyLong(), anyLong());
        verify(teamTaskRepository, never()).findByIdAndTeamId(anyLong(), anyLong());
    }

    @Test
    void patchStatus_notAssignee_doesNotSave() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        doThrow(new BusinessException(ErrorCode.NOT_TASK_ASSIGNEE, "只能更新分配给自己的任务状态"))
                .when(teamPermissionService)
                .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);

        UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
        req.setStatus(TeamTask.Status.DONE);

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req));

        verify(teamTaskRepository, never()).save(any(TeamTask.class));
    }

    @Test
    void patchStatus_requireTaskAssignee_throwsNotFound_doesNotTouchRepository() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        doThrow(new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"))
                .when(teamPermissionService)
                .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);

        UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
        req.setStatus(TeamTask.Status.DONE);

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req));

        assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        verify(teamTaskRepository, never()).findByIdAndTeamId(anyLong(), anyLong());
        verify(teamTaskRepository, never()).save(any(TeamTask.class));
    }

    @Test
    void patchStatus_afterAssigneeCheck_taskDisappeared_throwsNotFound() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        doNothing()
                .when(teamPermissionService)
                .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
        req.setStatus(TeamTask.Status.DONE);

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req));

        assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        verify(teamTaskRepository, never()).save(any(TeamTask.class));
    }

    @Test
    void patchStatus_membershipCheckedBeforeAssignee() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        doNothing()
                .when(teamPermissionService)
                .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);

        TeamTask task = sampleTask(TASK_ID, "标题不变");
        task.setAssigneeId(USER_ID);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
        when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
        req.setStatus(TeamTask.Status.IN_PROGRESS);

        teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

        InOrder order = inOrder(teamPermissionService);
        order.verify(teamPermissionService).requireMembership(TEAM_ID, USER_ID);
        order.verify(teamPermissionService).requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);
    }

    @Test
    void patchStatus_leavesNonStatusFieldsUnchanged() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        doNothing()
                .when(teamPermissionService)
                .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);

        TeamTask task = sampleTask(TASK_ID, "原题");
        task.setAssigneeId(USER_ID);
        task.setDescription("原描述");
        task.setPriority(TeamTask.Priority.HIGH);
        LocalDateTime due = LocalDateTime.of(2026, 12, 1, 9, 30);
        task.setDueAt(due);

        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
        when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

        UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
        req.setStatus(TeamTask.Status.DONE);

        teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

        assertEquals(TeamTask.Status.DONE, task.getStatus());
        assertEquals("原题", task.getTitle());
        assertEquals("原描述", task.getDescription());
        assertEquals(TeamTask.Priority.HIGH, task.getPriority());
        assertEquals(due, task.getDueAt());
    }

    private static TeamMember adminMember() {
        TeamMember m = new TeamMember();
        m.setRole(TeamRole.ADMIN);
        return m;
    }

    private static TeamTaskRequest sampleRequest(Long assigneeId) {
        TeamTaskRequest r = new TeamTaskRequest();
        r.setTitle("新");
        r.setDescription(null);
        r.setStatus(TeamTask.Status.TODO);
        r.setPriority(TeamTask.Priority.MEDIUM);
        r.setDueAt(LocalDateTime.of(2026, 8, 1, 12, 0));
        r.setAssigneeId(assigneeId);
        return r;
    }

    private static TeamTask sampleTask(long id, String title) {
        TeamTask t = new TeamTask();
        t.setId(id);
        t.setTeamId(TEAM_ID);
        t.setCreatorId(USER_ID);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(TeamTask.Status.TODO);
        t.setPriority(TeamTask.Priority.MEDIUM);
        t.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));
        t.setCreatedAt(LocalDateTime.of(2026, 5, 1, 10, 0));
        t.setUpdatedAt(LocalDateTime.of(2026, 5, 2, 10, 0));
        return t;
    }
}
