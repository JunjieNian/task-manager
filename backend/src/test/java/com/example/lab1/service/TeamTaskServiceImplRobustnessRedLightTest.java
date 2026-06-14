package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.TeamTaskServiceImpl;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * {@link TeamTaskServiceImpl} Lab3 依赖接入的鲁棒性 / 红灯测试。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TeamTaskServiceImpl 鲁棒性 / 红灯测试")
class TeamTaskServiceImplRobustnessRedLightTest {

    private static final long ADMIN_ID = 1L;
    private static final long TEAM_ID = 100L;
    private static final long TASK_ID = 50L;

    @Mock private TeamTaskRepository teamTaskRepository;
    @Mock private TeamMemberRepository teamMemberRepository;
    @Mock private UserRepository userRepository;
    @Mock private TeamPermissionService teamPermissionService;
    @Mock private TeamTaskDependencyService teamTaskDependencyService;
    @Mock private ActivityLogService activityLogService;
    @Mock private TaskOperationLogService taskOperationLogService;
    @Mock private CurrentUserIdProvider currentUserIdProvider;
    @InjectMocks private TeamTaskServiceImpl teamTaskService;

    @Test
    void patchStatus_notFound_neverCallsDependencyService() {
        TeamMember membership = new TeamMember();
        when(teamPermissionService.requireMembership(TEAM_ID, ADMIN_ID)).thenReturn(membership);
        doNothing().when(teamPermissionService).requireTaskAssignee(TEAM_ID, TASK_ID, ADMIN_ID);
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
        req.setStatus(TeamTask.Status.DONE);

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.patchStatus(ADMIN_ID, TEAM_ID, TASK_ID, req));

        verify(teamTaskDependencyService, never()).requireAllPredecessorsDone(TEAM_ID, TASK_ID);
    }

    @Test
    void updateTask_notFound_neverCallsDependencyService() {
        when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        TeamTaskRequest req = new TeamTaskRequest();
        req.setTitle("x");
        req.setStatus(TeamTask.Status.DONE);
        req.setPriority(TeamTask.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.now());

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.updateTask(ADMIN_ID, TEAM_ID, TASK_ID, req));

        verify(teamTaskDependencyService, never()).requireAllPredecessorsDone(TEAM_ID, TASK_ID);
    }

    @Test
    @Disabled("红灯：createTask 直接 DONE 未校验前置任务，与 updateTask/patchStatus 不一致")
    void createTask_toDone_shouldRequirePredecessorsDone() {
        when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
        when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                .thenAnswer(
                        inv -> {
                            TeamTask t = inv.getArgument(0);
                            t.setId(TASK_ID);
                            return t;
                        });

        TeamTaskRequest req = new TeamTaskRequest();
        req.setTitle("新建即完成");
        req.setStatus(TeamTask.Status.DONE);
        req.setPriority(TeamTask.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.now());

        teamTaskService.createTask(ADMIN_ID, TEAM_ID, req);

        verify(teamTaskDependencyService).requireAllPredecessorsDone(TEAM_ID, TASK_ID);
    }

    @Nested
    @DisplayName("Lab4 — createTask 操作日志")
    class CreateTaskOperationLog {

        @Test
        void createTask_onSuccess_recordsExactlyOneLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(
                            inv -> {
                                TeamTask t = inv.getArgument(0);
                                t.setId(TASK_ID);
                                return t;
                            });

            TeamTaskRequest req = new TeamTaskRequest();
            req.setTitle("日志红灯-创建");
            req.setStatus(TeamTask.Status.TODO);
            req.setPriority(TeamTask.Priority.MEDIUM);
            req.setDueAt(LocalDateTime.now());

            teamTaskService.createTask(ADMIN_ID, TEAM_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(ADMIN_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_CREATED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("日志红灯-创建"),
                            eq("创建了任务"),
                            eq(null));
        }

        @Test
        @Disabled("红灯：日志写入失败时任务创建应整笔回滚，需集成环境验证 @Transactional 回滚")
        void createTask_logWriteFails_shouldRollbackTask() {
            when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(
                            inv -> {
                                TeamTask t = inv.getArgument(0);
                                t.setId(TASK_ID);
                                return t;
                            });
            org.mockito.Mockito.doThrow(new RuntimeException("log failed"))
                    .when(taskOperationLogService)
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            any(),
                            any(),
                            any(),
                            any(),
                            any());

            TeamTaskRequest req = new TeamTaskRequest();
            req.setTitle("应回滚");
            req.setStatus(TeamTask.Status.TODO);
            req.setPriority(TeamTask.Priority.MEDIUM);
            req.setDueAt(LocalDateTime.now());

            assertThrows(
                    RuntimeException.class,
                    () -> teamTaskService.createTask(ADMIN_ID, TEAM_ID, req));
        }
    }

    @Nested
    @DisplayName("Lab4 — 状态变更操作日志")
    class StatusChangeOperationLog {

        @Test
        void patchStatus_onSuccess_recordsStatusChangeLog() {
            when(teamPermissionService.requireMembership(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, ADMIN_ID);

            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            task.setTitle("负责人改状态");
            task.setStatus(TeamTask.Status.TODO);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.IN_PROGRESS);

            teamTaskService.patchStatus(ADMIN_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(ADMIN_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("负责人改状态"),
                            eq("将任务状态从 TODO 改为 IN_PROGRESS"),
                            eq("{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}"));
        }

        @Test
        void patchStatus_sameStatus_doesNotRecordLog() {
            when(teamPermissionService.requireMembership(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, ADMIN_ID);

            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            task.setTitle("状态不变");
            task.setStatus(TeamTask.Status.TODO);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.TODO);

            teamTaskService.patchStatus(ADMIN_ID, TEAM_ID, TASK_ID, req);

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
        @Disabled("红灯：状态变更日志写入失败时 patchStatus 应整笔回滚")
        void patchStatus_logWriteFails_shouldRollbackStatus() {
            when(teamPermissionService.requireMembership(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            doNothing()
                    .when(teamPermissionService)
                    .requireTaskAssignee(TEAM_ID, TASK_ID, ADMIN_ID);

            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            task.setTitle("应回滚");
            task.setStatus(TeamTask.Status.TODO);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
            org.mockito.Mockito.doThrow(new RuntimeException("log failed"))
                    .when(taskOperationLogService)
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            any(),
                            any(),
                            any(),
                            any());

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.IN_PROGRESS);

            assertThrows(
                    RuntimeException.class,
                    () -> teamTaskService.patchStatus(ADMIN_ID, TEAM_ID, TASK_ID, req));
        }
    }

    @Nested
    @DisplayName("Lab4-final — 基本信息变更操作日志")
    class BasicInfoUpdateOperationLog {

        @Test
        void updateTask_onSuccess_recordsExactlyOneUpdatedLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            task.setTitle("原标题");
            task.setStatus(TeamTask.Status.TODO);
            task.setPriority(TeamTask.Priority.MEDIUM);
            task.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = new TeamTaskRequest();
            req.setTitle("新标题");
            req.setStatus(TeamTask.Status.TODO);
            req.setPriority(TeamTask.Priority.MEDIUM);
            req.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));

            teamTaskService.updateTask(ADMIN_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(ADMIN_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_UPDATED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("新标题"),
                            eq("更新了任务标题"),
                            any());
        }

        @Test
        @Disabled("红灯：基本信息日志写入失败时 updateTask 应整笔回滚")
        void updateTask_logWriteFails_shouldRollbackBasicInfoChanges() {
            when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            task.setTitle("回滚");
            task.setStatus(TeamTask.Status.TODO);
            task.setPriority(TeamTask.Priority.MEDIUM);
            task.setDueAt(LocalDateTime.now());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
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

            TeamTaskRequest req = new TeamTaskRequest();
            req.setTitle("应回滚");
            req.setStatus(TeamTask.Status.TODO);
            req.setPriority(TeamTask.Priority.MEDIUM);
            req.setDueAt(LocalDateTime.now());

            assertThrows(
                    RuntimeException.class,
                    () -> teamTaskService.updateTask(ADMIN_ID, TEAM_ID, TASK_ID, req));
        }
    }

    @Nested
    @DisplayName("Lab4-final — 负责人变更操作日志")
    class AssigneeChangeOperationLog {

        @Test
        void updateTask_onSuccess_recordsExactlyOneAssigneeChangedLog() {
            when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 5L))
                    .thenReturn(Optional.of(new TeamMember()));
            when(userRepository.findById(5L))
                    .thenReturn(Optional.of(userWithUsername(5L, "member_a")));

            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            task.setTitle("负责人");
            task.setStatus(TeamTask.Status.TODO);
            task.setPriority(TeamTask.Priority.MEDIUM);
            task.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(inv -> inv.getArgument(0));

            TeamTaskRequest req = new TeamTaskRequest();
            req.setTitle("负责人");
            req.setAssigneeId(5L);
            req.setStatus(TeamTask.Status.TODO);
            req.setPriority(TeamTask.Priority.MEDIUM);
            req.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));

            teamTaskService.updateTask(ADMIN_ID, TEAM_ID, TASK_ID, req);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(ADMIN_ID),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_ASSIGNEE_CHANGED),
                            eq(TaskLogTargetType.TEAM_TASK),
                            eq("负责人"),
                            eq("将任务负责人从 未指派 改为 member_a"),
                            any());
        }

        @Test
        @Disabled("红灯：负责人变更日志写入失败时 updateTask 应整笔回滚")
        void updateTask_logWriteFails_shouldRollbackAssigneeChanges() {
            when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamMemberRepository.findByTeamIdAndUserId(TEAM_ID, 5L))
                    .thenReturn(Optional.of(new TeamMember()));
            when(userRepository.findById(5L))
                    .thenReturn(Optional.of(userWithUsername(5L, "member_a")));

            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            task.setTitle("回滚负责人");
            task.setStatus(TeamTask.Status.TODO);
            task.setPriority(TeamTask.Priority.MEDIUM);
            task.setDueAt(LocalDateTime.now());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskRepository.save(org.mockito.ArgumentMatchers.any(TeamTask.class)))
                    .thenAnswer(inv -> inv.getArgument(0));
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

            TeamTaskRequest req = new TeamTaskRequest();
            req.setTitle("回滚负责人");
            req.setAssigneeId(5L);
            req.setStatus(TeamTask.Status.TODO);
            req.setPriority(TeamTask.Priority.MEDIUM);
            req.setDueAt(LocalDateTime.now());

            assertThrows(
                    RuntimeException.class,
                    () -> teamTaskService.updateTask(ADMIN_ID, TEAM_ID, TASK_ID, req));
        }

        private static com.example.lab1.entity.User userWithUsername(long id, String username) {
            com.example.lab1.entity.User user = new com.example.lab1.entity.User();
            user.setId(id);
            user.setUsername(username);
            user.setPasswordHash("hash");
            return user;
        }
    }

    @Test
    void deleteTask_withImpact_recordsActivityAndOperationLogs() {
        when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
        TeamTask task = new TeamTask();
        task.setId(TASK_ID);
        task.setTeamId(TEAM_ID);
        task.setTitle("依赖删除");
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
        when(teamTaskDependencyService.removeAllRelations(TEAM_ID, TASK_ID))
                .thenReturn(new com.example.lab1.dto.DependencyImpactVO(2, 1));

        teamTaskService.deleteTask(ADMIN_ID, TEAM_ID, TASK_ID);

        verify(teamTaskDependencyService).removeAllRelations(TEAM_ID, TASK_ID);
        verify(activityLogService)
                .record(
                        eq(TEAM_ID),
                        eq(ADMIN_ID),
                        eq("TASK_DELETED"),
                        eq("TEAM_TASK"),
                        eq(TASK_ID),
                        eq("{\"removedAsSuccessor\":2,\"removedAsPredecessor\":1,\"totalRemoved\":3}"));
        verify(taskOperationLogService)
                .recordTeamTaskAction(
                        eq(TEAM_ID),
                        eq(ADMIN_ID),
                        eq(TASK_ID),
                        eq(TaskLogAction.TASK_DELETED),
                        eq(TaskLogTargetType.TEAM_TASK),
                        eq("依赖删除"),
                        eq("删除了任务"),
                        eq(null));
    }

    @Nested
    @DisplayName("Lab4-final — 删除任务操作日志")
    class DeleteTaskOperationLog {

        @Test
        @Disabled("红灯：删除日志写入失败时 deleteTask 应整笔回滚")
        void deleteTask_logWriteFails_shouldRollbackDelete() {
            when(teamPermissionService.requireAdmin(TEAM_ID, ADMIN_ID)).thenReturn(new TeamMember());
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            task.setTitle("回滚");
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskDependencyService.removeAllRelations(TEAM_ID, TASK_ID))
                    .thenReturn(new com.example.lab1.dto.DependencyImpactVO(0, 0));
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
                    () -> teamTaskService.deleteTask(ADMIN_ID, TEAM_ID, TASK_ID));
        }
    }
}
