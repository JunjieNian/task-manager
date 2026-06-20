package com.example.lab1.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.controller.TeamTaskLogController;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.NotificationService;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;
import com.example.lab1.service.impl.TeamLifecycleServiceImpl;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Lab4-final 团队任务操作日志全场景集成测试（Service + H2 + GET 接口）。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamLifecycleServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4-final 团队任务操作日志 — 全场景集成")
class Lab4TeamTaskLogFinalIntegrationTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TeamTaskDependencyServiceImpl dependencyService;
    @Autowired private TeamLifecycleServiceImpl teamLifecycleService;
    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private NotificationService notificationService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private MockMvc logMvc;

    private long teamId;
    private long ownerUserId;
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

        ownerUserId = userRepository.save(user("final_owner")).getId();
        adminUserId = userRepository.save(user("final_admin")).getId();
        memberUserId = userRepository.save(user("final_member")).getId();
        outsiderUserId = userRepository.save(user("final_outsider")).getId();

        Team team = new Team();
        team.setName("final-log-team");
        teamId = teamRepository.save(team).getId();

        saveMember(ownerUserId, TeamRole.OWNER);
        saveMember(adminUserId, TeamRole.ADMIN);
        saveMember(memberUserId, TeamRole.MEMBER);

        logMvc =
                MockMvcBuilders.standaloneSetup(
                                new TeamTaskLogController(taskOperationLogService, currentUserIdProvider))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
    }

    @Nested
    @DisplayName("功能正确性 — 全 action 类型")
    class AllLogTypes {

        @Test
        void singleTask_accumulatesAllFinalLogTypes_readableViaHttp() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long predecessorId =
                    teamTaskService.createTask(adminUserId, teamId, sampleRequest("前置任务"));
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("全场景任务"));

            TeamTaskRequest basicUpdate = sampleRequest("全场景任务-新标题");
            basicUpdate.setDescription("新描述");
            basicUpdate.setPriority(TeamTask.Priority.HIGH);
            basicUpdate.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, basicUpdate);

            TeamTaskRequest assigneeUpdate = sampleRequest("全场景任务-新标题", memberUserId);
            assigneeUpdate.setDescription("新描述");
            assigneeUpdate.setPriority(TeamTask.Priority.HIGH);
            assigneeUpdate.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, assigneeUpdate);

            dependencyService.addDependency(adminUserId, teamId, taskId, predecessorId);
            dependencyService.removeDependency(adminUserId, teamId, taskId, predecessorId);

            TeamTask task = teamTaskRepository.findById(taskId).orElseThrow();
            task.setAssigneeId(adminUserId);
            teamTaskRepository.save(task);

            UpdateTeamTaskStatusRequest statusReq = new UpdateTeamTaskStatusRequest();
            statusReq.setStatus(TeamTask.Status.IN_PROGRESS);
            teamTaskService.patchStatus(adminUserId, teamId, taskId, statusReq);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data", hasSize(6)));

            Set<TaskLogAction> actions =
                    teamTaskLogRepository.findAll().stream()
                            .filter(log -> log.getTaskId().equals(taskId))
                            .map(log -> log.getAction())
                            .collect(Collectors.toSet());

            assertThat(actions)
                    .contains(
                            TaskLogAction.TASK_CREATED,
                            TaskLogAction.TASK_UPDATED,
                            TaskLogAction.TASK_ASSIGNEE_CHANGED,
                            TaskLogAction.TASK_DEPENDENCY_ADDED,
                            TaskLogAction.TASK_DEPENDENCY_REMOVED,
                            TaskLogAction.TASK_STATUS_CHANGED);
        }

        @Test
        void deleteTask_writesDeletedLog_queryFailsAfterRemoval() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("待删全场景"));

            teamTaskService.deleteTask(adminUserId, teamId, taskId);

            assertThat(teamTaskRepository.findById(taskId)).isEmpty();
            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_DELETED)
                    .hasSize(1);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                    .andExpect(jsonPath("$.data").value(nullValue()));

            assertEquals(2, teamTaskLogRepository.count());
        }

        @Test
        void memberLeave_writesUnassignedLog_onAssignedTask() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId =
                    teamTaskService.createTask(
                            adminUserId, teamId, sampleRequest("离队任务", memberUserId));

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);
            teamLifecycleService.leaveTeam(teamId, memberUserId);

            List<TaskLogVO> logs =
                    taskOperationLogService.listTeamTaskLogs(adminUserId, teamId, taskId, 20);

            assertThat(logs)
                    .extracting(TaskLogVO::getAction)
                    .contains(TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE);
            assertThat(teamTaskRepository.findById(taskId))
                    .isPresent()
                    .get()
                    .extracting(TeamTask::getAssigneeId)
                    .isNull();
        }
    }

    @Nested
    @DisplayName("边界与异常")
    class BoundaryAndErrors {

        @Test
        void blockedStatusChange_doesNotWriteStatusLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskA = teamTaskService.createTask(adminUserId, teamId, sampleRequest("阻塞-A"));
            long taskB = teamTaskService.createTask(adminUserId, teamId, sampleRequest("阻塞-B"));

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

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getTaskId().equals(taskA))
                    .extracting(log -> log.getAction())
                    .doesNotContain(TaskLogAction.TASK_STATUS_CHANGED);
        }

        @Test
        void leaveTeam_withoutAssignedTasks_doesNotWriteUnassignLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);
            teamTaskService.createTask(adminUserId, teamId, sampleRequest("无指派"));

            long before = teamTaskLogRepository.count();
            teamLifecycleService.leaveTeam(teamId, memberUserId);

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE)
                    .isEmpty();
            assertEquals(before, teamTaskLogRepository.count());
        }

        @Test
        void invalidDependencyAdd_doesNotWriteDependencyLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("非法依赖"));

            assertThrows(
                    BusinessException.class,
                    () -> dependencyService.addDependency(adminUserId, teamId, taskId, 999_999L));

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_DEPENDENCY_ADDED)
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("越权测试")
    class UnauthorizedAccess {

        @Test
        void outsiderCannotReadLogsAfterMultipleWrites() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("越权读"));

            TeamTaskRequest req = sampleRequest("越权读-改");
            req.setTitle("越权读-改");
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.message").value("您不是该团队成员"))
                    .andExpect(jsonPath("$.data").value(nullValue()));
        }
    }

    @Nested
    @DisplayName("红灯测试")
    class RedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：依赖日志写入失败时 addDependency 应整笔回滚")
        void dependencyLogWriteFails_edgeShouldNotPersist() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskA = teamTaskService.createTask(adminUserId, teamId, sampleRequest("回滚-A"));
            long taskB = teamTaskService.createTask(adminUserId, teamId, sampleRequest("回滚-B"));

            dependencyService.addDependency(adminUserId, teamId, taskA, taskB);

            assertThat(
                            dependencyService.listDependencies(adminUserId, teamId, taskA))
                    .isEmpty();
        }
    }

    private void saveMember(long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    private static User user(String username) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash("hash");
        return user;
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
