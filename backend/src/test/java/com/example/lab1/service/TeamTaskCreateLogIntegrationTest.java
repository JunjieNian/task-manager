package com.example.lab1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.dto.TeamTaskRequest;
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
@DisplayName("团队任务创建日志 — 集成测试")
class TeamTaskCreateLogIntegrationTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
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
        TeamTaskRequest req = new TeamTaskRequest();
        req.setTitle(title);
        req.setStatus(TeamTask.Status.TODO);
        req.setPriority(TeamTask.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }
}
