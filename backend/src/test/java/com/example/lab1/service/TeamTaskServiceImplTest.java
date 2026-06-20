package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.TeamTaskServiceImpl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * {@link TeamTaskServiceImpl} 单元测试（Mock 仓储与权限，不连库）。
 *
 * <p>覆盖以下场景（方法名即意图）：
 *
 * <ul>
 *   <li>权限：非成员 {@code NOT_TEAM_MEMBER}（list/get）；非 Admin 写操作 {@code REQUIRE_ADMIN}（create/update/delete）；
 *       非负责人 PATCH {@code NOT_TASK_ASSIGNEE}</li>
 *   <li>任务不存在 {@code TEAM_TASK_NOT_FOUND}：get / update / delete / patch（及 assignee 校验先于仓储时）</li>
 *   <li>assignee 非团队成员 {@code ASSIGNEE_NOT_TEAM_MEMBER}：create / update</li>
 *   <li>补充：Owner 写权限等价于 Admin；清空指派时不查成员表；负责人用户行缺失时展示名为 null</li>
 * </ul>
 */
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
    private UserRepository userRepository;

    @Mock
    private TeamPermissionService teamPermissionService;

    @Mock
    private TeamTaskDependencyService teamTaskDependencyService;

    @Mock
    private ActivityLogService activityLogService;

    @Mock
    private TaskOperationLogService taskOperationLogService;

    @Mock
    private CurrentUserIdProvider currentUserIdProvider;

    @InjectMocks
    private TeamTaskServiceImpl teamTaskService;

    @Test
    void listTasks_member_seesMappedVos() {
        TeamMember membership = new TeamMember();
        membership.setRole(TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(membership);

        TeamTask t1 = sampleTask(1L, "A");
        TeamTask t2 = sampleTask(2L, "B");
        when(teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(TEAM_ID)).thenReturn(List.of(t1, t2));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertEquals(2, list.size());
        assertEquals("A", list.get(0).getTitle());
        assertEquals("B", list.get(1).getTitle());
        verify(teamPermissionService).requireMembership(TEAM_ID, USER_ID);
        verify(teamTaskRepository).findByTeamIdOrderByDueAtAscIdAsc(TEAM_ID);
    }

    @Test
    void listTasks_noTasks_returnsEmptyList() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        when(teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(TEAM_ID)).thenReturn(List.of());

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertTrue(list.isEmpty());
        verify(userRepository, never()).findAllById(any());
    }

    @Test
    void listTasks_notMember_doesNotQueryTasks() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.listTasks(USER_ID, TEAM_ID));

        verify(teamTaskRepository, never()).findByTeamIdOrderByDueAtAscIdAsc(anyLong());
    }

    @Test
    void listTasks_resolvesCreatorAndAssigneeUsernames() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask t1 = sampleTask(1L, "A");
        t1.setCreatorId(10L);
        t1.setAssigneeId(20L);
        when(teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(TEAM_ID)).thenReturn(List.of(t1));

        User alice = new User();
        alice.setId(10L);
        alice.setUsername("alice");
        User bob = new User();
        bob.setId(20L);
        bob.setUsername("bob");
        when(userRepository.findAllById(any())).thenReturn(List.of(alice, bob));

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertEquals("alice", list.get(0).getCreatorName());
        assertEquals("bob", list.get(0).getAssigneeName());
    }

    /** 多条任务共用同一创建人时，用户 ID 去重后只查一次库。 */
    @Test
    void listTasks_deduplicatesUserIdsBeforeBatchLoad() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask t1 = sampleTask(1L, "A");
        TeamTask t2 = sampleTask(2L, "B");
        long sharedCreator = 10L;
        t1.setCreatorId(sharedCreator);
        t2.setCreatorId(sharedCreator);
        when(teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(TEAM_ID)).thenReturn(List.of(t1, t2));

        User alice = new User();
        alice.setId(sharedCreator);
        alice.setUsername("alice");
        when(userRepository.findAllById(argThat(ids -> ids instanceof Set && ((Set<?>) ids).size() == 1)))
                .thenReturn(List.of(alice));

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertEquals("alice", list.get(0).getCreatorName());
        assertEquals("alice", list.get(1).getCreatorName());
    }

    /** 用户表无对应记录时展示名为 null（防御性，不抛 NPE）。 */
    @Test
    void listTasks_missingUserRow_leavesNamesNull() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask t1 = sampleTask(1L, "A");
        t1.setCreatorId(999L);
        when(teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(TEAM_ID)).thenReturn(List.of(t1));
        when(userRepository.findAllById(any())).thenReturn(List.of());

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertNull(list.get(0).getCreatorName());
        assertNull(list.get(0).getAssigneeName());
    }

    @Test
    void getTask_member_returnsVo() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask task = sampleTask(TASK_ID, "详情");
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

        User u = new User();
        u.setId(USER_ID);
        u.setUsername("self");
        when(userRepository.findAllById(any())).thenReturn(List.of(u));

        TeamTaskVO vo = teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID);

        assertEquals(TASK_ID, vo.getId());
        assertEquals("详情", vo.getTitle());
        assertEquals("self", vo.getCreatorName());
        verify(teamTaskRepository).findByIdAndTeamId(TASK_ID, TEAM_ID);
    }

    /** 未指派负责人时 assigneeName 保持 null，且不向用户名映射查询 assignee。 */
    @Test
    void getTask_unassigned_assigneeNameNull() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask task = sampleTask(TASK_ID, "无指派");
        task.setAssigneeId(null);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

        User creator = new User();
        creator.setId(USER_ID);
        creator.setUsername("creator_only");
        when(userRepository.findAllById(any())).thenReturn(List.of(creator));

        TeamTaskVO vo = teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID);

        assertNull(vo.getAssigneeName());
        assertEquals("creator_only", vo.getCreatorName());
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
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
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

    /** 创建时写入团队 id 与创建人 id，供「我的任务」等按 assignee 聚合场景依赖。 */
    @Test
    void createTask_savedEntityHasTeamIdAndCreatorId() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskRepository.save(any(TeamTask.class)))
                .thenAnswer(
                        inv -> {
                            TeamTask t = inv.getArgument(0);
                            t.setId(200L);
                            return t;
                        });

        teamTaskService.createTask(USER_ID, TEAM_ID, sampleRequest(null));

        ArgumentCaptor<TeamTask> captor = ArgumentCaptor.forClass(TeamTask.class);
        verify(teamTaskRepository).save(captor.capture());
        TeamTask saved = captor.getValue();
        assertEquals(TEAM_ID, saved.getTeamId());
        assertEquals(USER_ID, saved.getCreatorId());
    }

    @Test
    void createTask_recordsCreationLog() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskRepository.save(any(TeamTask.class)))
                .thenAnswer(
                        inv -> {
                            TeamTask t = inv.getArgument(0);
                            t.setId(200L);
                            return t;
                        });

        TeamTaskRequest req = sampleRequest(null);
        teamTaskService.createTask(USER_ID, TEAM_ID, req);

        verify(taskOperationLogService)
                .recordTeamTaskAction(
                        eq(TEAM_ID),
                        eq(USER_ID),
                        eq(200L),
                        eq(TaskLogAction.TASK_CREATED),
                        eq(TaskLogTargetType.TEAM_TASK),
                        eq(req.getTitle()),
                        eq("创建了任务"),
                        eq(null));
    }

    @Test
    void createTask_withAssignee_checksTeamMembership() {
        long assigneeUserId = 5L;
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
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
        verify(taskOperationLogService, never()).recordTeamTaskAction(
                anyLong(), anyLong(), anyLong(), any(), any(), any(), any(), any());
    }

    @Test
    void createTask_notAdmin_throwsBeforeSave() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.createTask(USER_ID, TEAM_ID, sampleRequest(null)));

        verify(teamTaskRepository, never()).save(any(TeamTask.class));
        verify(taskOperationLogService, never())
                .recordTeamTaskAction(
                        anyLong(), anyLong(), anyLong(), any(), any(), any(), any(), any());
    }

    @Nested
    @DisplayName("Lab4 — createTask 操作日志")
    class CreateTaskOperationLog {

        @Test
        void createTask_usesCurrentUserIdAsActor_notUserIdParameter() {
            long actorFromSecurity = 999L;
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(actorFromSecurity);
            when(teamTaskRepository.save(any(TeamTask.class)))
                    .thenAnswer(
                            inv -> {
                                TeamTask t = inv.getArgument(0);
                                t.setId(400L);
                                return t;
                            });

            teamTaskService.createTask(USER_ID, TEAM_ID, sampleRequest(null));

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(actorFromSecurity),
                            eq(400L),
                            eq(TaskLogAction.TASK_CREATED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            any(),
                            eq("创建了任务"),
                            eq(null));
        }
    }

    @Nested
    @DisplayName("Lab4 — 状态变更操作日志")
    class StatusChangeOperationLog {

        @Test
        void patchStatus_recordsStatusChangeLog() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask task = sampleTask(TASK_ID, "状态日志");
            task.setAssigneeId(USER_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.IN_PROGRESS);

            teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("状态日志"),
                            eq("将任务状态从 TODO 改为 IN_PROGRESS"),
                            eq("{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}"));
        }

        @Test
        void patchStatus_sameStatus_doesNotRecordLog() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);

            TeamTask task = sampleTask(TASK_ID, "不变");
            task.setAssigneeId(USER_ID);
            task.setStatus(TeamTask.Status.TODO);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(), anyLong(), anyLong(), any(), any(), any(), any(), any());
        }

        @Test
        void updateTask_recordsStatusChangeLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "管理员改状态");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("管理员改状态");
            req.setStatus(TeamTask.Status.DONE);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("管理员改状态"),
                            eq("将任务状态从 TODO 改为 DONE"),
                            eq("{\"oldStatus\":\"TODO\",\"newStatus\":\"DONE\"}"));
        }

        @Test
        void updateTask_blockedByDependency_doesNotRecordStatusLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            TeamTask existing = sampleTask(TASK_ID, "阻塞");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            doThrow(new BusinessException(ErrorCode.BLOCKED_BY_DEPENDENCY, "还有 1 个前置任务未完成"))
                    .when(teamTaskDependencyService)
                    .requireAllPredecessorsDone(TEAM_ID, TASK_ID);

            TeamTaskRequest req = sampleRequest(null);
            req.setStatus(TeamTask.Status.DONE);

            assertThrows(
                    BusinessException.class,
                    () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void patchStatus_usesCurrentUserIdAsActor() {
            long actorFromSecurity = 888L;
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);
            when(currentUserIdProvider.currentUserId()).thenReturn(actorFromSecurity);

            TeamTask task = sampleTask(TASK_ID, "actor 校验");
            task.setAssigneeId(USER_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.IN_PROGRESS);
            teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(actorFromSecurity),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void patchStatus_notAssignee_neverRecordsStatusLog() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            doThrow(new BusinessException(ErrorCode.NOT_TASK_ASSIGNEE, "只能更新分配给自己的任务状态"))
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.DONE);

            assertThrows(
                    BusinessException.class,
                    () -> teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req));

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_titleOnlyChange_doesNotRecordStatusLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());

            TeamTask existing = sampleTask(TASK_ID, "旧标题");
            existing.setStatus(TeamTask.Status.TODO);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("仅改标题");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }
    }

    @Nested
    @DisplayName("Lab4-final — 基本信息变更操作日志")
    class BasicInfoUpdateOperationLog {

        @Test
        void updateTask_titleChange_recordsTaskUpdated() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "旧标题");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("新标题");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("新标题"),
                            eq("更新了任务标题"),
                            eq("{\"changes\":[{\"field\":\"title\",\"oldValue\":\"旧标题\",\"newValue\":\"新标题\"}]}"));
        }

        @Test
        void updateTask_multipleBasicFields_recordsCombinedSummary() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "任务");
            existing.setPriority(TeamTask.Priority.MEDIUM);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("任务");
            req.setPriority(TeamTask.Priority.HIGH);
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("任务"),
                            eq("更新了任务优先级"),
                            eq("{\"changes\":[{\"field\":\"priority\",\"oldValue\":\"MEDIUM\",\"newValue\":\"HIGH\"}]}"));
        }

        @Test
        void updateTask_onlyAssigneeChange_doesNotRecordTaskUpdated() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            long assigneeUserId = 5L;
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, assigneeUserId))
                    .thenReturn(Optional.of(new TeamMember()));
            when(userRepository.findById(assigneeUserId))
                    .thenReturn(Optional.of(userWithId(assigneeUserId, "team_member")));

            TeamTask existing = sampleTask(TASK_ID, "负责人不变更基本信息");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(assigneeUserId);
            req.setTitle("负责人不变更基本信息");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());
            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("负责人不变更基本信息"),
                            eq("将任务负责人从 未指派 改为 team_member"),
                            eq("{\"oldAssigneeId\":null,\"newAssigneeId\":5,\"oldAssigneeName\":\"未指派\",\"newAssigneeName\":\"team_member\"}"));
        }

        @Test
        void updateTask_titleAndStatusChange_recordsBothLogs() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "旧标题");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("新标题");
            req.setStatus(TeamTask.Status.IN_PROGRESS);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("新标题"),
                            eq("更新了任务标题"),
                            any());
            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("新标题"),
                            eq("将任务状态从 TODO 改为 IN_PROGRESS"),
                            any());
        }

        @Test
        void updateTask_noBasicInfoChange_doesNotRecordTaskUpdated() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());

            TeamTask existing = sampleTask(TASK_ID, "不变");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("不变");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_descriptionChange_recordsTaskUpdated() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "描述任务");
            existing.setDescription("旧描述");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("描述任务");
            req.setDescription("新描述");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("描述任务"),
                            eq("更新了任务描述"),
                            eq("{\"changes\":[{\"field\":\"description\",\"oldValue\":\"旧描述\",\"newValue\":\"新描述\"}]}"));
        }

        @Test
        void updateTask_dueAtChange_recordsTaskUpdated() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "截止任务");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            LocalDateTime newDue = LocalDateTime.of(2026, 9, 1, 18, 0);
            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("截止任务");
            req.setDueAt(newDue);
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            eq("截止任务"),
                            eq("更新了任务截止时间"),
                            eq("{\"changes\":[{\"field\":\"dueAt\",\"oldValue\":\"2026-06-01T12:00\",\"newValue\":\"2026-09-01T18:00\"}]}"));
        }

        @Test
        void updateTask_titleWithQuotes_escapesDetailJson() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "plain");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("含\"引号\"标题");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            eq("含\"引号\"标题"),
                            eq("更新了任务标题"),
                            eq("{\"changes\":[{\"field\":\"title\",\"oldValue\":\"plain\",\"newValue\":\"含\\\"引号\\\"标题\"}]}"));
        }

        @Test
        void updateTask_usesCurrentUserIdAsActor() {
            long actorFromSecurity = 777L;
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(actorFromSecurity);

            TeamTask existing = sampleTask(TASK_ID, "actor");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("新 actor 标题");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(actorFromSecurity),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void patchStatus_neverRecordsTaskUpdated() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);

            TeamTask task = sampleTask(TASK_ID, "仅状态");
            task.setAssigneeId(USER_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.IN_PROGRESS);
            teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());
        }
    }

    @Nested
    @DisplayName("Lab4-final — 基本信息变更异常与边界")
    class BasicInfoUpdateErrorsAndBoundary {

        @Test
        void updateTask_notAdmin_throwsRequireAdminAndNoLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID))
                    .thenThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限"));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("越权改标题");

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.REQUIRE_ADMIN, ex.getCode());
            assertEquals("需要团队管理员或负责人权限", ex.getMessage());
            verify(teamTaskRepository, never()).save(any(TeamTask.class));
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_taskNotFound_throwsAndNoLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("不存在");

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
            assertEquals("团队任务不存在", ex.getMessage());
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            any(),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_invalidAssignee_throwsAndNoLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID))
                    .thenReturn(Optional.of(sampleTask(TASK_ID, "指派校验")));
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 99L)).thenReturn(Optional.empty());

            TeamTaskRequest req = sampleRequest(99L);
            req.setTitle("指派校验");

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, ex.getCode());
            assertEquals("指派对象不是该团队成员", ex.getMessage());
            verify(teamTaskRepository, never()).save(any(TeamTask.class));
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_blockedByDependency_doesNotRecordTaskUpdated() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());

            TeamTask existing = sampleTask(TASK_ID, "依赖阻塞");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            doThrow(new BusinessException(ErrorCode.BLOCKED_BY_DEPENDENCY, "还有 1 个前置任务未完成"))
                    .when(teamTaskDependencyService)
                    .requireAllPredecessorsDone(TEAM_ID, TASK_ID);

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("依赖阻塞新标题");
            req.setStatus(TeamTask.Status.DONE);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, ex.getCode());
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_clearDescription_recordsNullInDetailJson() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "清空描述");
            existing.setDescription("待清空");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("清空描述");
            req.setDescription(null);
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            eq("清空描述"),
                            eq("更新了任务描述"),
                            eq("{\"changes\":[{\"field\":\"description\",\"oldValue\":\"待清空\",\"newValue\":null}]}"));
        }
    }

    @Nested
    @DisplayName("Lab4-final — 基本信息变更红灯测试")
    class BasicInfoUpdateRedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：基本信息日志写入失败时 updateTask 应整笔回滚")
        void updateTask_logWriteFails_shouldRollbackTaskChanges() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "回滚标题");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));
            org.mockito.Mockito.doThrow(new RuntimeException("log failed"))
                    .when(taskOperationLogService)
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("应回滚标题");
            req.setStatus(TeamTask.Status.TODO);

            assertThrows(
                    RuntimeException.class,
                    () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));
        }
    }

    @Nested
    @DisplayName("Lab4-final — 负责人变更操作日志")
    class AssigneeChangeOperationLog {

        @Test
        void updateTask_reassignAssignee_recordsTaskAssigneeChanged() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "负责人变更");
            existing.setAssigneeId(5L);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userRepository.findById(5L)).thenReturn(Optional.of(userWithId(5L, "member_a")));
            when(userRepository.findById(10L)).thenReturn(Optional.of(userWithId(10L, "member_b")));
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 10L))
                    .thenReturn(Optional.of(new TeamMember()));

            TeamTaskRequest req = sampleRequest(10L);
            req.setTitle("负责人变更");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("负责人变更"),
                            eq("将任务负责人从 member_a 改为 member_b"),
                            eq("{\"oldAssigneeId\":5,\"newAssigneeId\":10,\"oldAssigneeName\":\"member_a\",\"newAssigneeName\":\"member_b\"}"));
        }

        @Test
        void updateTask_unassignAssignee_recordsTaskAssigneeChanged() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            TeamTask existing = sampleTask(TASK_ID, "取消指派");
            existing.setAssigneeId(5L);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));
            when(userRepository.findById(5L)).thenReturn(Optional.of(userWithId(5L, "member_a")));

            TeamTaskRequest req = sampleRequest(null);
            req.setTitle("取消指派");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            eq("取消指派"),
                            eq("将任务负责人从 member_a 改为 未指派"),
                            eq("{\"oldAssigneeId\":5,\"newAssigneeId\":null,\"oldAssigneeName\":\"member_a\",\"newAssigneeName\":\"未指派\"}"));
        }

        @Test
        void updateTask_sameAssignee_doesNotRecordAssigneeLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            long assigneeUserId = 5L;
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, assigneeUserId))
                    .thenReturn(Optional.of(new TeamMember()));

            TeamTask existing = sampleTask(TASK_ID, "负责人不变");
            existing.setAssigneeId(assigneeUserId);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(assigneeUserId);
            req.setTitle("负责人不变");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_invalidAssignee_throwsAndNoAssigneeLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID))
                    .thenReturn(Optional.of(sampleTask(TASK_ID, "负责人校验")));
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 99L)).thenReturn(Optional.empty());

            TeamTaskRequest req = sampleRequest(99L);

            assertThrows(
                    BusinessException.class,
                    () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_assigneeAndTitleChange_recordsBothLogTypes() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 5L))
                    .thenReturn(Optional.of(new TeamMember()));
            when(userRepository.findById(5L)).thenReturn(Optional.of(userWithId(5L, "member_a")));

            TeamTask existing = sampleTask(TASK_ID, "旧标题");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(5L);
            req.setTitle("新标题");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            any(),
                            any(),
                            any(),
                            any());
            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }
    }

    @Nested
    @DisplayName("Lab4-final — 负责人变更异常与边界")
    class AssigneeChangeErrorsAndBoundary {

        @Test
        void updateTask_notAdmin_throwsRequireAdminAndNoAssigneeLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID))
                    .thenThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要管理员或拥有者权限"));

            TeamTaskRequest req = sampleRequest(5L);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.REQUIRE_ADMIN, ex.getCode());
            assertEquals("需要管理员或拥有者权限", ex.getMessage());
            verify(teamTaskRepository, never()).save(any(TeamTask.class));
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_taskNotFound_throwsAndNoAssigneeLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

            TeamTaskRequest req = sampleRequest(5L);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
            assertEquals("团队任务不存在", ex.getMessage());
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_invalidAssignee_throwsWithMessageAndNoAssigneeLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID))
                    .thenReturn(Optional.of(sampleTask(TASK_ID, "负责人校验")));
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 99L)).thenReturn(Optional.empty());

            TeamTaskRequest req = sampleRequest(99L);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, ex.getCode());
            assertEquals("指派对象不是该团队成员", ex.getMessage());
            verify(teamTaskRepository, never()).save(any(TeamTask.class));
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_blockedByDependency_doesNotRecordAssigneeChanged() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());

            TeamTask existing = sampleTask(TASK_ID, "依赖阻塞改负责人");
            existing.setAssigneeId(10L);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            doThrow(new BusinessException(ErrorCode.BLOCKED_BY_DEPENDENCY, "还有 1 个前置任务未完成"))
                    .when(teamTaskDependencyService)
                    .requireAllPredecessorsDone(TEAM_ID, TASK_ID);

            TeamTaskRequest req = sampleRequest(5L);
            req.setStatus(TeamTask.Status.DONE);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, ex.getCode());
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void updateTask_assigneeAndStatusChange_recordsBothLogTypes() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 10L))
                    .thenReturn(Optional.of(new TeamMember()));
            when(userRepository.findById(5L)).thenReturn(Optional.of(userWithId(5L, "member_a")));
            when(userRepository.findById(10L)).thenReturn(Optional.of(userWithId(10L, "member_b")));

            TeamTask existing = sampleTask(TASK_ID, "状态与负责人");
            existing.setAssigneeId(5L);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(10L);
            req.setTitle("状态与负责人");
            req.setStatus(TeamTask.Status.IN_PROGRESS);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());
            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            any(),
                            eq("状态与负责人"),
                            eq("将任务状态从 TODO 改为 IN_PROGRESS"),
                            any());
        }

        @Test
        void updateTask_missingUserRecord_showsUnknownInAssigneeLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 10L))
                    .thenReturn(Optional.of(new TeamMember()));
            when(userRepository.findById(5L)).thenReturn(Optional.empty());
            when(userRepository.findById(10L)).thenReturn(Optional.of(userWithId(10L, "member_b")));

            TeamTask existing = sampleTask(TASK_ID, "缺失用户");
            existing.setAssigneeId(5L);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(10L);
            req.setTitle("缺失用户");
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            eq("缺失用户"),
                            eq("将任务负责人从 Unknown 改为 member_b"),
                            eq("{\"oldAssigneeId\":5,\"newAssigneeId\":10,\"oldAssigneeName\":\"Unknown\",\"newAssigneeName\":\"member_b\"}"));
        }
    }

    @Nested
    @DisplayName("Lab4-final — 负责人变更红灯测试")
    class AssigneeChangeRedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：负责人变更日志写入失败时 updateTask 应整笔回滚")
        void updateTask_assigneeLogWriteFails_shouldRollbackTaskChanges() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 5L))
                    .thenReturn(Optional.of(new TeamMember()));
            when(userRepository.findById(5L)).thenReturn(Optional.of(userWithId(5L, "member_a")));

            TeamTask existing = sampleTask(TASK_ID, "回滚负责人");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));
            org.mockito.Mockito.doThrow(new RuntimeException("log failed"))
                    .when(taskOperationLogService)
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());

            TeamTaskRequest req = sampleRequest(5L);
            req.setTitle("回滚负责人");
            req.setStatus(TeamTask.Status.TODO);

            assertThrows(
                    RuntimeException.class,
                    () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));
        }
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
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID))
                .thenReturn(Optional.of(sampleTask(TASK_ID, "负责人校验")));
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 99L)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, sampleRequest(99L)));

        assertEquals(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, ex.getCode());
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
        when(teamTaskDependencyService.removeAllRelations(TEAM_ID, TASK_ID))
                .thenReturn(new DependencyImpactVO(0, 0));

        teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID);

        verify(teamTaskRepository).delete(existing);
    }

    /** 与 {@link #createTask_ownerRole_persistsAndReturnsId()} 对称：{@code requireAdmin} 含 Owner。 */
    @Test
    void deleteTask_owner_deletes() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(ownerMember());
        TeamTask existing = sampleTask(TASK_ID, "负责人删");
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
        when(teamTaskDependencyService.removeAllRelations(TEAM_ID, TASK_ID))
                .thenReturn(new DependencyImpactVO(0, 0));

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

    /** {@code requireAdmin} 对 Owner 放行（与 {@link com.example.lab1.service.impl.TeamPermissionServiceImpl} 一致）。 */
    @Test
    void createTask_ownerRole_persistsAndReturnsId() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(ownerMember());
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskRepository.save(any(TeamTask.class)))
                .thenAnswer(
                        inv -> {
                            TeamTask t = inv.getArgument(0);
                            t.setId(301L);
                            return t;
                        });

        long id = teamTaskService.createTask(USER_ID, TEAM_ID, sampleRequest(null));

        assertEquals(301L, id);
        verify(teamTaskRepository).save(any(TeamTask.class));
        verify(teamMemberRepository, never()).findByTeamIdAndUserId(anyLong(), anyLong());
    }

    /** 更新为「不指派」时 assigneeId 置空且不触发成员表校验。 */
    @Test
    void updateTask_clearAssigneeToNull_skipsTeamMemberLookup() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        TeamTask existing = sampleTask(TASK_ID, "旧");
        existing.setAssigneeId(5L);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
        when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

        TeamTaskRequest req = sampleRequest(null);
        req.setTitle("新标题");

        teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

        assertNull(existing.getAssigneeId());
        verify(teamMemberRepository, never()).findByTeamIdAndUserId(anyLong(), anyLong());
        verify(teamTaskRepository).save(existing);
    }

    /** 负责人 id 在 user 表无记录时 assigneeName 为 null，creatorName 仍可解析。 */
    @Test
    void getTask_assigneeUserRowMissing_assigneeNameNull() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask task = sampleTask(TASK_ID, "部分用户缺失");
        task.setAssigneeId(77L);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

        User creator = new User();
        creator.setId(USER_ID);
        creator.setUsername("creator");
        when(userRepository.findAllById(any())).thenReturn(List.of(creator));

        TeamTaskVO vo = teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID);

        assertEquals("creator", vo.getCreatorName());
        assertNull(vo.getAssigneeName());
    }

    @Test
    void getTask_assigneeNoLongerMember_marksAssigneeLeftTeam() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask task = sampleTask(TASK_ID, "已离队负责人");
        task.setAssigneeId(77L);
        task.setStatus(TeamTask.Status.DONE);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
        when(userRepository.findAllById(any()))
                .thenReturn(List.of(userWithId(USER_ID, "creator"), userWithId(77L, "left_member")));
        TeamMember currentMember = new TeamMember();
        currentMember.setUserId(USER_ID);
        when(teamMemberRepository.findByTeamId(TEAM_ID)).thenReturn(List.of(currentMember));

        TeamTaskVO vo = teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID);

        assertEquals("left_member", vo.getAssigneeName());
        assertTrue(vo.isAssigneeLeftTeam());
    }

    @Test
    void updateTask_doneTaskWithLeftAssigneeAndStillDone_keepsHistoricalAssignee() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        TeamTask existing = sampleTask(TASK_ID, "已完成历史负责人");
        existing.setAssigneeId(77L);
        existing.setStatus(TeamTask.Status.DONE);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 77L)).thenReturn(Optional.empty());
        when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

        TeamTaskRequest req = sampleRequest(77L);
        req.setStatus(TeamTask.Status.DONE);
        req.setTitle("已完成历史负责人");

        teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

        assertEquals(77L, existing.getAssigneeId());
        verify(teamTaskRepository).save(existing);
    }

    @Test
    void updateTask_reopenDoneTaskWithLeftAssignee_autoClearsAssignee() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(userRepository.findById(77L)).thenReturn(Optional.of(userWithId(77L, "left_member")));
        TeamTask existing = sampleTask(TASK_ID, "重启任务");
        existing.setAssigneeId(77L);
        existing.setStatus(TeamTask.Status.DONE);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
        when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 77L)).thenReturn(Optional.empty());
        when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

        TeamTaskRequest req = sampleRequest(77L);
        req.setTitle("重启任务");
        req.setStatus(TeamTask.Status.IN_PROGRESS);

        teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

        assertNull(existing.getAssigneeId());
        verify(taskOperationLogService)
                .recordTeamTaskAction(
                        eq(TEAM_ID),
                        eq(USER_ID),
                        eq(TASK_ID),
                        eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                        eq(TaskLogTargetType.TEAM_TASK),
                        eq("重启任务"),
                        eq("将任务负责人从 left_member 改为 未指派"),
                        argThat(detail -> detail != null && detail.contains("\"newAssigneeId\":null")));
    }

    /** 更新时 assignee 合法但任务不存在 → 仅 {@code TEAM_TASK_NOT_FOUND}，且不保存。 */
    @Test
    void updateTask_assigneeValidButTaskNotFound_throwsNotFound() {
        when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        TeamTaskRequest req = sampleRequest(5L);

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

        assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        verify(teamTaskRepository, never()).save(any(TeamTask.class));
    }

    @Nested
    @DisplayName("updateTask — DONE 前置校验（Lab3）")
    class UpdateTaskDoneDependencyCheck {

        @Test
        void statusDone_callsRequireAllPredecessorsDone() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            TeamTask existing = sampleTask(TASK_ID, "t");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setStatus(TeamTask.Status.DONE);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(teamTaskDependencyService).requireAllPredecessorsDone(TEAM_ID, TASK_ID);
            assertEquals(TeamTask.Status.DONE, existing.getStatus());
        }

        @Test
        void statusNotDone_skipsPredecessorCheck() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            TeamTask existing = sampleTask(TASK_ID, "t");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = sampleRequest(null);
            req.setStatus(TeamTask.Status.IN_PROGRESS);

            teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req);

            verify(teamTaskDependencyService, never()).requireAllPredecessorsDone(anyLong(), anyLong());
        }

        @Test
        void blockedByDependency_doesNotApplyDone() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            TeamTask existing = sampleTask(TASK_ID, "t");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            doThrow(new BusinessException(ErrorCode.BLOCKED_BY_DEPENDENCY, "还有 1 个前置任务未完成"))
                    .when(teamTaskDependencyService)
                    .requireAllPredecessorsDone(TEAM_ID, TASK_ID);

            TeamTaskRequest req = sampleRequest(null);
            req.setStatus(TeamTask.Status.DONE);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(USER_ID, TEAM_ID, TASK_ID, req));

            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, ex.getCode());
            assertEquals(TeamTask.Status.TODO, existing.getStatus());
            verify(teamTaskRepository, never()).save(any(TeamTask.class));
        }
    }

    @Nested
    @DisplayName("patchStatus — DONE 前置校验（Lab3）")
    class PatchStatusDoneDependencyCheck {

        @Test
        void statusDone_callsRequireAllPredecessorsDone() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);
            TeamTask task = sampleTask(TASK_ID, "t");
            task.setAssigneeId(USER_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.DONE);

            teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

            verify(teamTaskDependencyService).requireAllPredecessorsDone(TEAM_ID, TASK_ID);
            assertEquals(TeamTask.Status.DONE, task.getStatus());
        }

        @Test
        void statusNotDone_skipsPredecessorCheck() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, USER_ID);
            TeamTask task = sampleTask(TASK_ID, "t");
            task.setAssigneeId(USER_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(any(TeamTask.class))).thenAnswer(inv -> inv.getArgument(0));

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.IN_PROGRESS);

            teamTaskService.patchStatus(USER_ID, TEAM_ID, TASK_ID, req);

            verify(teamTaskDependencyService, never()).requireAllPredecessorsDone(anyLong(), anyLong());
        }
    }

    @Nested
    @DisplayName("deleteTask — 先 removeAllRelations 再 delete（Lab3）")
    class DeleteTaskDependencyCleanup {

        @Test
        void removesRelationsBeforeDelete() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            TeamTask existing = sampleTask(TASK_ID, "待删");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskDependencyService.removeAllRelations(TEAM_ID, TASK_ID))
                    .thenReturn(new DependencyImpactVO(1, 1));

            teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID);

            InOrder order = inOrder(teamTaskDependencyService, activityLogService, taskOperationLogService, teamTaskRepository);
            order.verify(teamTaskDependencyService).removeAllRelations(TEAM_ID, TASK_ID);
            order.verify(activityLogService)
                    .record(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq("TASK_DELETED"),
                            eq("TEAM_TASK"),
                            eq(TASK_ID),
                            org.mockito.ArgumentMatchers.contains("\"totalRemoved\":2"));
            order.verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_DELETED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("待删"),
                            eq("删除了任务"),
                            eq(null));
            order.verify(teamTaskRepository).delete(existing);
        }

        @Test
        void noRelations_skipsActivityLogButRecordsTaskDeletedLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            TeamTask existing = sampleTask(TASK_ID, "无依赖");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskDependencyService.removeAllRelations(TEAM_ID, TASK_ID))
                    .thenReturn(new DependencyImpactVO(0, 0));

            teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID);

            verify(activityLogService, never())
                    .record(anyLong(), anyLong(), any(), any(), any(), any());
            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_DELETED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("无依赖"),
                            eq("删除了任务"),
                            eq(null));
            verify(teamTaskRepository).delete(existing);
        }

        @Test
        void notFound_neverCallsRemoveAllRelations() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

            assertThrows(
                    BusinessException.class,
                    () -> teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID));

            verify(teamTaskDependencyService, never()).removeAllRelations(anyLong(), anyLong());
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_DELETED),
                            any(),
                            any(),
                            any(),
                            any());
            verify(teamTaskRepository, never()).delete(any(TeamTask.class));
        }
    }

    @Nested
    @DisplayName("Lab4-final — 删除任务操作日志")
    class DeleteTaskOperationLog {

        @Test
        void deleteTask_recordsTaskDeletedBeforeDelete() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            TeamTask existing = sampleTask(TASK_ID, "删除日志");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskDependencyService.removeAllRelations(TEAM_ID, TASK_ID))
                    .thenReturn(new DependencyImpactVO(0, 0));

            teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID);

            InOrder order = inOrder(taskOperationLogService, teamTaskRepository);
            order.verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(USER_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_DELETED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("删除日志"),
                            eq("删除了任务"),
                            eq(null));
            order.verify(teamTaskRepository).delete(existing);
        }
    }

    @Nested
    @DisplayName("Lab4-final — 删除任务异常与边界")
    class DeleteTaskErrorsAndBoundary {

        @Test
        void deleteTask_notAdmin_throwsAndNoDeleteLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID))
                    .thenThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要管理员或拥有者权限"));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID));

            assertEquals(ErrorCode.REQUIRE_ADMIN, ex.getCode());
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_DELETED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void deleteTask_notFound_throwsAndNoDeleteLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID));

            assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
            assertEquals("团队任务不存在", ex.getMessage());
            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_DELETED),
                            any(),
                            any(),
                            any(),
                            any());
        }
    }

    @Nested
    @DisplayName("Lab4-final — 删除任务红灯测试")
    class DeleteTaskRedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：删除日志写入失败时 deleteTask 应整笔回滚")
        void deleteTask_logWriteFails_shouldRollbackDelete() {
            when(teamPermissionService.requireAdmin(TEAM_ID, USER_ID)).thenReturn(adminMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            TeamTask existing = sampleTask(TASK_ID, "回滚删除");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(existing));
            when(teamTaskDependencyService.removeAllRelations(TEAM_ID, TASK_ID))
                    .thenReturn(new DependencyImpactVO(0, 0));
            org.mockito.Mockito.doThrow(new RuntimeException("log failed"))
                    .when(taskOperationLogService)
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_DELETED),
                            any(),
                            any(),
                            any(),
                            any());

            assertThrows(
                    RuntimeException.class,
                    () -> teamTaskService.deleteTask(USER_ID, TEAM_ID, TASK_ID));
        }
    }

    private static TeamMember adminMember() {
        TeamMember m = new TeamMember();
        m.setRole(TeamRole.ADMIN);
        return m;
    }

    private static TeamMember ownerMember() {
        TeamMember m = new TeamMember();
        m.setRole(TeamRole.OWNER);
        return m;
    }

    private static TeamTaskRequest sampleRequest(Long assigneeId) {
        TeamTaskRequest r = new TeamTaskRequest();
        r.setTitle("新");
        r.setDescription(null);
        r.setStatus(TeamTask.Status.TODO);
        r.setPriority(TeamTask.Priority.MEDIUM);
        r.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));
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

    private static User userWithId(long id, String username) {
        User user = new User();
        user.setId(id);
        user.setUsername(username);
        user.setPasswordHash("hash");
        return user;
    }
}
