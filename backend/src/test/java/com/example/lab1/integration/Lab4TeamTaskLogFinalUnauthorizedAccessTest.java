package com.example.lab1.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.controller.TeamTaskLogController;
import com.example.lab1.dto.TeamTaskRequest;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

/**
 * Lab4-final 团队任务操作日志越权与写路径拒绝测试：无权限操作不得产生日志。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4-final 团队任务操作日志 — 越权测试")
class Lab4TeamTaskLogFinalUnauthorizedAccessTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TeamTaskDependencyServiceImpl dependencyService;
    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private MockMvc logMvc;

    private long teamId;
    private long adminUserId;
    private long memberUserId;
    private long outsiderUserId;

    @BeforeEach
    void seed() {
        teamTaskLogRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        adminUserId = userRepository.save(user("final_auth_admin")).getId();
        memberUserId = userRepository.save(user("final_auth_member")).getId();
        outsiderUserId = userRepository.save(user("final_auth_outsider")).getId();

        Team team = new Team();
        team.setName("final-auth-team");
        teamId = teamRepository.save(team).getId();

        saveMember(adminUserId, TeamRole.ADMIN);
        saveMember(memberUserId, TeamRole.MEMBER);

        logMvc =
                MockMvcBuilders.standaloneSetup(
                                new TeamTaskLogController(taskOperationLogService, currentUserIdProvider))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
    }

    @Nested
    @DisplayName("写路径越权 — 不得产生日志")
    class WritePathUnauthorized {

        @Test
        void memberUpdateTask_rejected_noUpdatedOrAssigneeLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("成员改任务"));

            TeamTaskRequest req = sampleRequest("非法改标题", memberUserId);
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            BusinessException denied =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(memberUserId, teamId, taskId, req));
            assertEquals(ErrorCode.REQUIRE_ADMIN, denied.getCode());

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getTaskId().equals(taskId))
                    .extracting(log -> log.getAction())
                    .containsExactly(TaskLogAction.TASK_CREATED);
        }

        @Test
        void memberDeleteTask_rejected_noDeletedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("成员删任务"));

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            BusinessException denied =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.deleteTask(memberUserId, teamId, taskId));
            assertEquals(ErrorCode.REQUIRE_ADMIN, denied.getCode());

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_DELETED)
                    .isEmpty();
        }

        @Test
        void invalidAssigneeUpdate_rejected_noAssigneeLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("非法负责人"));

            TeamTaskRequest req = sampleRequest("非法负责人", 999_999L);

            BusinessException denied =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(adminUserId, teamId, taskId, req));
            assertEquals(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, denied.getCode());

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_ASSIGNEE_CHANGED)
                    .isEmpty();
        }

        @Test
        void memberAddDependency_rejected_noDependencyLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskA = teamTaskService.createTask(adminUserId, teamId, sampleRequest("依赖-A"));
            long taskB = teamTaskService.createTask(adminUserId, teamId, sampleRequest("依赖-B"));

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            BusinessException denied =
                    assertThrows(
                            BusinessException.class,
                            () -> dependencyService.addDependency(memberUserId, teamId, taskA, taskB));
            assertEquals(ErrorCode.REQUIRE_ADMIN, denied.getCode());

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_DEPENDENCY_ADDED)
                    .isEmpty();
        }
    }

    @Nested
    @DisplayName("读路径越权 — final 多日志场景")
    class ReadPathUnauthorized {

        @Test
        void outsiderCannotReadLogs_afterMultipleFinalWrites() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("多日志越权"));

            TeamTaskRequest req = sampleRequest("多日志越权-改", memberUserId);
            req.setDescription("d");
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            assertThat(teamTaskLogRepository.count()).isGreaterThan(1);

            when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.data").value(nullValue()));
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
