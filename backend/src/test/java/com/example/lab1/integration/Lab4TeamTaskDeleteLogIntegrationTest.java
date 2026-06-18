package com.example.lab1.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.controller.TeamTaskController;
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
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

/**
 * Lab4-final：团队任务删除（{@code TASK_DELETED}）集成与越权测试。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4-final 团队任务删除日志 — 集成/越权")
class Lab4TeamTaskDeleteLogIntegrationTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private MockMvc taskMvc;
    private MockMvc logMvc;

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

        adminUserId = userRepository.save(user("delete_admin")).getId();
        memberUserId = userRepository.save(user("delete_member")).getId();
        outsiderUserId = userRepository.save(user("delete_outsider")).getId();

        Team team = new Team();
        team.setName("delete-log-team");
        teamId = teamRepository.save(team).getId();

        saveMember(adminUserId, TeamRole.ADMIN);
        saveMember(memberUserId, TeamRole.MEMBER);

        taskMvc =
                MockMvcBuilders.standaloneSetup(
                                new TeamTaskController(teamTaskService, currentUserIdProvider))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
        logMvc =
                MockMvcBuilders.standaloneSetup(
                                new TeamTaskLogController(taskOperationLogService, currentUserIdProvider))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
    }

    @Nested
    @DisplayName("功能正确性")
    class FunctionalCorrectness {

        @Test
        void deleteViaHttp_persistsTaskDeletedLogAfterTaskRemoved() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("待删除任务");

            taskMvc.perform(delete("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("删除成功"));

            assertThat(teamTaskRepository.findById(taskId)).isEmpty();
            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_DELETED)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            entity -> {
                                assertEquals(taskId, entity.getTaskId());
                                assertEquals(teamId, entity.getTeamId());
                                assertEquals(adminUserId, entity.getActorId());
                                assertEquals("delete_admin", entity.getActorNameSnapshot());
                                assertEquals("删除了任务", entity.getSummary());
                                assertEquals("待删除任务", entity.getTaskTitleSnapshot());
                                assertEquals(null, entity.getDetailJson());
                            });
            assertEquals(2, teamTaskLogRepository.count());
        }

        @Test
        void deleteViaService_persistsTaskDeletedLogWithCreatedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("Service 删除"));

            teamTaskService.deleteTask(adminUserId, teamId, taskId);

            assertThat(teamTaskRepository.findById(taskId)).isEmpty();
            assertThat(teamTaskLogRepository.findAll())
                    .extracting(log -> log.getAction())
                    .containsExactlyInAnyOrder(TaskLogAction.TASK_CREATED, TaskLogAction.TASK_DELETED);
        }
    }

    @Nested
    @DisplayName("边界与异常")
    class BoundaryAndErrors {

        @Test
        void memberDeleteForbidden_noDeleteLogAppended() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("成员不可删");

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            taskMvc.perform(delete("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN))
                    .andExpect(jsonPath("$.message").value("需要管理员或拥有者权限"))
                    .andExpect(jsonPath("$.data").value(nullValue()));

            assertEquals(1, teamTaskLogRepository.count());
            assertThat(teamTaskRepository.findById(taskId)).isPresent();
        }

        @Test
        void outsiderDeleteForbidden_noDeleteLogAppended() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("局外人不可删");

            when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

            taskMvc.perform(delete("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.message").value("您不是该团队成员"))
                    .andExpect(jsonPath("$.data").value(nullValue()));

            assertEquals(1, teamTaskLogRepository.count());
        }

        @Test
        void deleteNonExistentTask_returnsNotFoundWithoutDeleteLog() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            createTaskViaHttp("占位");

            taskMvc.perform(delete("/api/teams/{teamId}/tasks/{taskId}", teamId, 999_999L))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                    .andExpect(jsonPath("$.message").value("团队任务不存在"));

            assertEquals(1, teamTaskLogRepository.count());
        }

        @Test
        void afterDelete_queryLogsReturnsNotFoundBecauseTaskRemoved() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("删后不可查");

            teamTaskService.deleteTask(adminUserId, teamId, taskId);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            logMvc.perform(
                            org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get(
                                    "/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND));

            assertThat(teamTaskLogRepository.findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            teamId, taskId, org.springframework.data.domain.PageRequest.of(0, 20)))
                    .hasSize(2);
        }

        @Test
        void listLogsService_afterDelete_taskNotFound() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("删后 Service 查"));

            teamTaskService.deleteTask(adminUserId, teamId, taskId);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () ->
                                    taskOperationLogService.listTeamTaskLogs(
                                            memberUserId, teamId, taskId, 20));

            assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        }
    }

    @Nested
    @DisplayName("红灯测试")
    class RedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：删除日志写入失败时 deleteTask 应整笔回滚")
        void deleteLogWriteFails_taskShouldNotBeRemoved() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("红灯回滚"));

            teamTaskService.deleteTask(adminUserId, teamId, taskId);

            assertThat(teamTaskRepository.findById(taskId)).isPresent();
        }
    }

    private long createTaskViaHttp(String title) throws Exception {
        String body =
                """
                {
                  "title": "%s",
                  "description": null,
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-12-31T23:59:59",
                  "assigneeId": null
                }
                """
                        .formatted(title);

        String response =
                taskMvc.perform(
                                post("/api/teams/{teamId}/tasks", teamId)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(body))
                        .andExpect(status().isOk())
                        .andReturn()
                        .getResponse()
                        .getContentAsString();

        return extractIdFromCreateResponse(response);
    }

    private static long extractIdFromCreateResponse(String json) {
        int idx = json.indexOf("\"id\":");
        if (idx < 0) {
            throw new IllegalStateException("create response missing id: " + json);
        }
        int start = idx + 5;
        int end = start;
        while (end < json.length() && Character.isDigit(json.charAt(end))) {
            end++;
        }
        return Long.parseLong(json.substring(start, end));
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
        TeamTaskRequest req = new TeamTaskRequest();
        req.setTitle(title);
        req.setStatus(TeamTask.Status.TODO);
        req.setPriority(TeamTask.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }
}
