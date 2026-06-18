package com.example.lab1.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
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
 * Lab4-final：团队任务基本信息变更（{@code TASK_UPDATED}）集成与越权测试。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4-final 团队任务基本信息变更日志 — 集成/越权")
class Lab4TeamTaskBasicInfoLogIntegrationTest {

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

        adminUserId = userRepository.save(user("basic_admin")).getId();
        memberUserId = userRepository.save(user("basic_member")).getId();
        outsiderUserId = userRepository.save(user("basic_outsider")).getId();

        Team team = new Team();
        team.setName("basic-info-log-team");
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
        void putUpdateTitle_memberCanQueryTaskUpdatedViaHttp() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("HTTP 基本信息");

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                                            {
                                              "title": "HTTP 新标题",
                                              "description": null,
                                              "status": "TODO",
                                              "priority": "MEDIUM",
                                              "dueAt": "2026-12-31T23:59:59",
                                              "assigneeId": null
                                            }
                                            """))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.message").value("更新成功"));

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(2)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_UPDATED"))
                    .andExpect(jsonPath("$.data[0].summary").value("更新了任务标题"))
                    .andExpect(jsonPath("$.data[0].taskTitleSnapshot").value("HTTP 新标题"))
                    .andExpect(jsonPath("$.data[0].detailJson")
                            .value("{\"changes\":[{\"field\":\"title\",\"oldValue\":\"HTTP 基本信息\",\"newValue\":\"HTTP 新标题\"}]}"));
        }

        @Test
        void updateTask_descriptionAndDueAt_persistedInDatabase() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("落库任务"));

            TeamTaskRequest req = sampleRequest("落库任务");
            req.setDescription("集成描述");
            req.setDueAt(LocalDateTime.of(2027, 1, 15, 10, 30));
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_UPDATED)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            entity -> {
                                assertEquals("更新了任务描述、截止时间", entity.getSummary());
                                assertThat(entity.getDetailJson()).contains("\"field\":\"description\"");
                                assertThat(entity.getDetailJson()).contains("\"field\":\"dueAt\"");
                            });
        }
    }

    @Nested
    @DisplayName("边界与异常")
    class BoundaryAndErrors {

        @Test
        void member_putUpdateForbidden_noTaskUpdatedLogAppended() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("成员不可改");

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                                            {
                                              "title": "成员越权改标题",
                                              "description": null,
                                              "status": "TODO",
                                              "priority": "MEDIUM",
                                              "dueAt": "2026-12-31T23:59:59",
                                              "assigneeId": null
                                            }
                                            """))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN))
                    .andExpect(jsonPath("$.message").value("需要管理员或拥有者权限"))
                    .andExpect(jsonPath("$.data").value(nullValue()));

            assertEquals(1, teamTaskLogRepository.count());
            assertEquals(TaskLogAction.TASK_CREATED, teamTaskLogRepository.findAll().get(0).getAction());
        }

        @Test
        void outsider_cannotQueryLogsAfterAdminUpdatesBasicInfo() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("越权查询");

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                                            {
                                              "title": "管理员已改",
                                              "description": "秘密",
                                              "status": "TODO",
                                              "priority": "HIGH",
                                              "dueAt": "2026-12-31T23:59:59",
                                              "assigneeId": null
                                            }
                                            """))
                    .andExpect(status().isOk());

            assertEquals(2, teamTaskLogRepository.count());

            when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.message").value("您不是该团队成员"))
                    .andExpect(jsonPath("$.data").value(nullValue()));
        }

        @Test
        void putInvalidAssignee_returnsBadRequestWithoutTaskUpdatedLog() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("非法指派");

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            """
                                            {
                                              "title": "非法指派",
                                              "description": null,
                                              "status": "TODO",
                                              "priority": "MEDIUM",
                                              "dueAt": "2026-12-31T23:59:59",
                                              "assigneeId": 999999
                                            }
                                            """))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.message").value("指派对象不是该团队成员"));

            assertEquals(1, teamTaskLogRepository.count());
        }

        @Test
        void assigneeOnlyChange_writesTaskAssigneeChangedNotTaskUpdated() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("仅改负责人"));

            TeamTaskRequest req = sampleRequest("仅改负责人");
            req.setAssigneeId(memberUserId);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_UPDATED)
                    .isEmpty();
            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_ASSIGNEE_CHANGED)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            log ->
                                    assertEquals(
                                            "将任务负责人从 未指派 改为 basic_member",
                                            log.getSummary()));
            assertEquals(2, teamTaskLogRepository.count());
        }
    }

    @Nested
    @DisplayName("红灯测试")
    class RedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：非法 JSON 字段不应导致 500 而丢失错误提示")
        void putMalformedBody_shouldReturnParamErrorNotServerError() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("畸形请求");

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{invalid"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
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
