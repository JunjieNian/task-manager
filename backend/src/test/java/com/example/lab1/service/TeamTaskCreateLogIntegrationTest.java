package com.example.lab1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;
import com.example.lab1.service.impl.TeamTaskServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

/**
 * Lab4 团队任务「创建写日志 + 查询」垂直切片集成测试（H2 + 真实日志 Service）。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("团队任务操作日志 — 集成测试")
class TeamTaskCreateLogIntegrationTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TeamTaskDependencyServiceImpl dependencyService;
    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private long teamId;
    private long adminUserId;
    private long memberUserId;
    private long outsiderUserId;

    @BeforeEach
    void seed() {
        teamTaskLogRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        adminUserId = userRepository.save(user("team_admin")).getId();
        memberUserId = userRepository.save(user("team_member")).getId();
        outsiderUserId = userRepository.save(user("outsider")).getId();

        Team team = new Team();
        team.setName("log-it-team");
        teamId = teamRepository.save(team).getId();

        saveMember(adminUserId, TeamRole.ADMIN);
        saveMember(memberUserId, TeamRole.MEMBER);
    }

    @Nested
    @DisplayName("功能正确性")
    class FunctionalCorrectness {

        @Test
        void createTask_persistsCreationLogReadableByMember() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("集成创建任务"));

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(1, logs.size());
            TaskLogVO log = logs.get(0);
            assertEquals(taskId, log.getTaskId());
            assertEquals(teamId, log.getTeamId());
            assertEquals(TaskLogAction.TASK_CREATED, log.getAction());
            assertEquals(TaskLogTargetType.TEAM_TASK, log.getTargetType());
            assertEquals("创建了任务", log.getSummary());
            assertEquals("集成创建任务", log.getTaskTitleSnapshot());
            assertEquals(adminUserId, log.getActorId());
            assertEquals("team_admin", log.getActorName());
            assertThat(log.getCreatedAt()).isNotNull();
        }

        @Test
        void createTask_logStoredInDatabase() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("落库校验"));

            assertThat(teamTaskLogRepository.findAll())
                    .hasSize(1)
                    .first()
                    .satisfies(
                            entity -> {
                                assertEquals(teamId, entity.getTeamId());
                                assertEquals(taskId, entity.getTaskId());
                                assertEquals(TaskLogAction.TASK_CREATED, entity.getAction());
                                assertEquals("team_admin", entity.getActorNameSnapshot());
                            });
        }

        @Test
        void createTwoTasks_eachHasOwnCreationLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskOne = teamTaskService.createTask(adminUserId, teamId, sampleRequest("任务一"));
            long taskTwo = teamTaskService.createTask(adminUserId, teamId, sampleRequest("任务二"));

            List<TaskLogVO> logsOne =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskOne, 20);
            List<TaskLogVO> logsTwo =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskTwo, 20);

            assertEquals(1, logsOne.size());
            assertEquals(1, logsTwo.size());
            assertEquals("任务一", logsOne.get(0).getTaskTitleSnapshot());
            assertEquals("任务二", logsTwo.get(0).getTaskTitleSnapshot());
        }

        @Test
        void patchStatus_appendsStatusChangeLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("状态变更任务"));

            TeamTask task = teamTaskRepository.findById(taskId).orElseThrow();
            task.setAssigneeId(adminUserId);
            teamTaskRepository.save(task);

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.IN_PROGRESS);
            teamTaskService.patchStatus(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(2, logs.size());
            assertEquals(TaskLogAction.TASK_STATUS_CHANGED, logs.get(0).getAction());
            assertEquals("将任务状态从 TODO 改为 IN_PROGRESS", logs.get(0).getSummary());
            assertEquals(TaskLogAction.TASK_CREATED, logs.get(1).getAction());
        }

        @Test
        void updateTask_byAdmin_appendsStatusChangeLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("管理员改状态"));

            TeamTaskRequest req = sampleRequest("管理员改状态");
            req.setStatus(TeamTask.Status.IN_PROGRESS);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(2, logs.size());
            assertEquals(TaskLogAction.TASK_STATUS_CHANGED, logs.get(0).getAction());
            assertEquals("将任务状态从 TODO 改为 IN_PROGRESS", logs.get(0).getSummary());
            assertEquals(
                    "{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}", logs.get(0).getDetailJson());
        }

        @Test
        void updateTask_byAdmin_appendsBasicInfoLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("基本信息任务"));

            TeamTaskRequest req = sampleRequest("基本信息任务");
            req.setTitle("更新后的标题");
            req.setDescription("新描述");
            req.setPriority(TeamTask.Priority.HIGH);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(2, logs.size());
            assertEquals(TaskLogAction.TASK_UPDATED, logs.get(0).getAction());
            assertEquals("更新了任务标题、描述、优先级", logs.get(0).getSummary());
            assertEquals("更新后的标题", logs.get(0).getTaskTitleSnapshot());
            assertThat(logs.get(0).getDetailJson()).contains("\"field\":\"title\"");
            assertEquals(TaskLogAction.TASK_CREATED, logs.get(1).getAction());
        }

        @Test
        void updateTask_reassignAssignee_appendsAssigneeChangedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long assigneeA = userRepository.save(user("负责人A")).getId();
            long assigneeB = userRepository.save(user("负责人B")).getId();
            saveMemberOnTeam(assigneeA, TeamRole.MEMBER);
            saveMemberOnTeam(assigneeB, TeamRole.MEMBER);

            long taskId =
                    teamTaskService.createTask(
                            adminUserId, teamId, sampleRequest("负责人集成", assigneeA));

            TeamTaskRequest req = sampleRequest("负责人集成", assigneeB);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            var logs = taskOperationLogService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(2, logs.size());
            assertEquals(TaskLogAction.TASK_ASSIGNEE_CHANGED, logs.get(0).getAction());
            assertEquals("将任务负责人从 负责人A 改为 负责人B", logs.get(0).getSummary());
        }
    }

    @Nested
    @DisplayName("负责人变更日志 — 边界与异常")
    class AssigneeChangeLogBoundary {

        @Test
        void updateTask_invalidAssignee_throws60403_logCountUnchanged() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("非法负责人"));

            TeamTaskRequest req = sampleRequest("非法负责人", outsiderUserId);
            req.setStatus(TeamTask.Status.TODO);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(adminUserId, teamId, taskId, req));

            assertEquals(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, ex.getCode());
            assertEquals("指派对象不是该团队成员", ex.getMessage());
            assertEquals(1, teamTaskLogRepository.count());
        }

        @Test
        void updateTask_unassignAssignee_appendsAssigneeChangedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long assigneeId = userRepository.save(user("待取消")).getId();
            saveMember(assigneeId, TeamRole.MEMBER);

            long taskId =
                    teamTaskService.createTask(
                            adminUserId, teamId, sampleRequest("取消指派集成", assigneeId));

            TeamTaskRequest req = sampleRequest("取消指派集成", null);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(2, logs.size());
            assertEquals(TaskLogAction.TASK_ASSIGNEE_CHANGED, logs.get(0).getAction());
            assertEquals("将任务负责人从 待取消 改为 未指派", logs.get(0).getSummary());
        }

        @Test
        void updateTask_assigneeAndStatusChange_appendsBothLogs() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long assigneeId = userRepository.save(user("状态负责人")).getId();
            saveMember(assigneeId, TeamRole.MEMBER);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("双日志负责人", null));

            TeamTaskRequest req = sampleRequest("双日志负责人", assigneeId);
            req.setStatus(TeamTask.Status.IN_PROGRESS);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskId, 20);

            assertEquals(3, logs.size());
            assertEquals(TaskLogAction.TASK_STATUS_CHANGED, logs.get(0).getAction());
            assertEquals(TaskLogAction.TASK_ASSIGNEE_CHANGED, logs.get(1).getAction());
            assertEquals(TaskLogAction.TASK_CREATED, logs.get(2).getAction());
        }

        @Test
        void updateTask_sameAssignee_doesNotAppendAssigneeLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId =
                    teamTaskService.createTask(
                            adminUserId, teamId, sampleRequest("负责人不变", memberUserId));

            TeamTaskRequest req = sampleRequest("负责人不变", memberUserId);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            assertEquals(1, teamTaskLogRepository.count());
        }
    }

    @Nested
    @DisplayName("删除任务日志 — 边界与异常")
    class DeleteTaskLogBoundary {

        @Test
        void deleteTask_appendsTaskDeletedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("删除集成"));

            teamTaskService.deleteTask(adminUserId, teamId, taskId);

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_DELETED)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            entity -> {
                                assertEquals("删除了任务", entity.getSummary());
                                assertEquals("删除集成", entity.getTaskTitleSnapshot());
                                assertEquals(adminUserId, entity.getActorId());
                            });
            assertEquals(2, teamTaskLogRepository.count());
        }

        @Test
        void deleteTask_memberForbidden_logCountUnchanged() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("成员删"));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.deleteTask(memberUserId, teamId, taskId));

            assertEquals(ErrorCode.REQUIRE_ADMIN, ex.getCode());
            assertEquals(1, teamTaskLogRepository.count());
        }
    }

    @Nested
    @DisplayName("基本信息变更日志 — 边界")
    class BasicInfoUpdateLogBoundary {

        @Test
        void updateTask_onlyDueAtChange_appendsSingleTaskUpdatedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("截止边界"));

            TeamTaskRequest req = sampleRequest("截止边界");
            req.setDueAt(LocalDateTime.of(2027, 3, 1, 8, 0));
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(2, logs.size());
            assertEquals(TaskLogAction.TASK_UPDATED, logs.get(0).getAction());
            assertEquals("更新了任务截止时间", logs.get(0).getSummary());
        }

        @Test
        void updateTask_sameBasicInfo_doesNotAppendTaskUpdatedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("无变化"));

            TeamTaskRequest req = sampleRequest("无变化");
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskId, 20);

            assertEquals(1, logs.size());
            assertEquals(TaskLogAction.TASK_CREATED, logs.get(0).getAction());
        }

        @Test
        void updateTask_titleAndStatusChange_appendsBothLogTypes() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("双日志"));

            TeamTaskRequest req = sampleRequest("双日志新标题");
            req.setStatus(TeamTask.Status.IN_PROGRESS);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskId, 20);

            assertEquals(3, logs.size());
            assertEquals(TaskLogAction.TASK_STATUS_CHANGED, logs.get(0).getAction());
            assertEquals(TaskLogAction.TASK_UPDATED, logs.get(1).getAction());
            assertEquals(TaskLogAction.TASK_CREATED, logs.get(2).getAction());
        }
    }

    @Nested
    @DisplayName("状态变更日志 — 边界")
    class StatusChangeLogBoundary {

        @Test
        void patchStatus_sameStatus_doesNotAppendLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("状态不变"));

            TeamTask task = teamTaskRepository.findById(taskId).orElseThrow();
            task.setAssigneeId(adminUserId);
            teamTaskRepository.save(task);

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.patchStatus(adminUserId, teamId, taskId, req);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskId, 20);

            assertEquals(1, logs.size());
            assertEquals(TaskLogAction.TASK_CREATED, logs.get(0).getAction());
        }

        @Test
        void patchStatus_blockedByDependency_doesNotAppendStatusLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskA = teamTaskService.createTask(adminUserId, teamId, sampleRequest("依赖-A"));
            long taskB = teamTaskService.createTask(adminUserId, teamId, sampleRequest("依赖-B"));

            TeamTask taskAEntity = teamTaskRepository.findById(taskA).orElseThrow();
            taskAEntity.setAssigneeId(adminUserId);
            teamTaskRepository.save(taskAEntity);

            dependencyService.addDependency(adminUserId, teamId, taskA, taskB);

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.DONE);

            BusinessException blocked =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.patchStatus(adminUserId, teamId, taskA, req));
            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, blocked.getCode());

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskA, 20);

            assertEquals(2, logs.size());
            assertThat(logs)
                    .extracting(TaskLogVO::getAction)
                    .containsExactlyInAnyOrder(
                            TaskLogAction.TASK_CREATED, TaskLogAction.TASK_DEPENDENCY_ADDED);
            assertThat(logs)
                    .noneMatch(log -> log.getAction() == TaskLogAction.TASK_STATUS_CHANGED);
        }

        @Test
        void statusChangeLog_persistedWithDetailJson() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("detail_json"));

            TeamTask task = teamTaskRepository.findById(taskId).orElseThrow();
            task.setAssigneeId(adminUserId);
            teamTaskRepository.save(task);

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.DONE);
            teamTaskService.patchStatus(adminUserId, teamId, taskId, req);

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_STATUS_CHANGED)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            entity ->
                                    assertEquals(
                                            "{\"oldStatus\":\"TODO\",\"newStatus\":\"DONE\"}",
                                            entity.getDetailJson()));
        }
    }

    @Nested
    @DisplayName("边界与权限")
    class BoundaryAndPermissions {

        @Test
        void listLogs_taskWithoutCreateLog_returnsEmpty() {
            TeamTask task = teamTaskRepository.save(directTask("无日志任务"));

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, task.getId(), 20);

            assertThat(logs).isEmpty();
        }

        @Test
        void listLogs_outsiderRejected() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("权限校验"));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () ->
                                    taskOperationLogService.listTeamTaskLogs(
                                            outsiderUserId, teamId, taskId, 20));

            assertEquals(ErrorCode.NOT_TEAM_MEMBER, ex.getCode());
        }

        @Test
        void listLogs_nonExistentTask_returnsNotFound() {
            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () ->
                                    taskOperationLogService.listTeamTaskLogs(
                                            adminUserId, teamId, 999_999L, 20));

            assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        }

        @Test
        void listLogs_limitZero_stillReturnsExistingLogs() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("limit 边界"));

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskId, 0);

            assertEquals(1, logs.size());
        }
    }

    private void saveMember(long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    private void saveMemberOnTeam(long userId, TeamRole role) {
        saveMember(userId, role);
    }

    private static User user(String username) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash("hash");
        return user;
    }

    private TeamTask directTask(String title) {
        TeamTask task = new TeamTask();
        task.setTeamId(teamId);
        task.setCreatorId(adminUserId);
        task.setTitle(title);
        task.setStatus(TeamTask.Status.TODO);
        task.setPriority(TeamTask.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }

    private static TeamTaskRequest sampleRequest(String title) {
        return sampleRequest(title, null);
    }

    private static TeamTaskRequest sampleRequest(String title, Long assigneeId) {
        TeamTaskRequest req = new TeamTaskRequest();
        req.setTitle(title);
        req.setAssigneeId(assigneeId);
        req.setStatus(TeamTask.Status.TODO);
        req.setPriority(TeamTask.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }
}
