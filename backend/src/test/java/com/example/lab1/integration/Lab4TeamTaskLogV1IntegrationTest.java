package com.example.lab1.integration;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.controller.TeamTaskController;
import com.example.lab1.controller.TeamTaskLogController;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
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

/**
 * Lab4 第一版三项能力端到端集成测试（H2 + 真实 Service + MockMvc）。
 * <ul>
 *   <li>创建团队任务写日志</li>
 *   <li>修改团队任务状态写日志</li>
 *   <li>{@code GET /api/teams/{teamId}/tasks/{taskId}/logs}</li>
 * </ul>
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4 v1 团队任务操作日志 — 集成测试")
class Lab4TeamTaskLogV1IntegrationTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private MockMvc taskMvc;
    private MockMvc logMvc;

    private long teamId;
    private long adminUserId;
    private long memberUserId;

    @BeforeEach
    void seed() {
        teamTaskLogRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        adminUserId = userRepository.save(user("lab4_admin")).getId();
        memberUserId = userRepository.save(user("lab4_member")).getId();

        Team team = new Team();
        team.setName("lab4-v1-team");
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
    @DisplayName("功能正确性 — TC-11 及状态变更日志")
    class FunctionalCorrectness {

        @Test
        @DisplayName("TC-11: 创建团队任务后 GET 接口返回 TASK_CREATED 日志")
        void tc11_createTaskThenQueryLogsViaHttp() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            String createBody =
                    """
                    {
                      "title": "TC-11 集成任务",
                      "description": null,
                      "status": "TODO",
                      "priority": "MEDIUM",
                      "dueAt": "2026-12-31T23:59:59",
                      "assigneeId": null
                    }
                    """;

            String createResponse =
                    taskMvc.perform(
                                    post("/api/teams/{teamId}/tasks", teamId)
                                            .contentType(MediaType.APPLICATION_JSON)
                                            .content(createBody))
                            .andExpect(status().isOk())
                            .andExpect(jsonPath("$.data.id").isNumber())
                            .andReturn()
                            .getResponse()
                            .getContentAsString();

            long taskId = extractIdFromCreateResponse(createResponse);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data", hasSize(1)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_CREATED"))
                    .andExpect(jsonPath("$.data[0].summary").value("创建了任务"))
                    .andExpect(jsonPath("$.data[0].taskTitleSnapshot").value("TC-11 集成任务"))
                    .andExpect(jsonPath("$.data[0].actorName").value("lab4_admin"))
                    .andExpect(jsonPath("$.data[0].teamId").value(teamId))
                    .andExpect(jsonPath("$.data[0].taskId").value(taskId));
        }

        @Test
        @DisplayName("PATCH 状态变更后 GET 接口返回 TASK_STATUS_CHANGED 日志")
        void patchStatusThenQueryLogsViaHttp() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = createTaskViaHttp("状态变更集成", memberUserId);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            taskMvc.perform(
                            patch("/api/teams/{teamId}/tasks/{taskId}/status", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"status\":\"IN_PROGRESS\"}"))
                    .andExpect(status().isOk());

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(2)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_STATUS_CHANGED"))
                    .andExpect(jsonPath("$.data[0].summary")
                            .value("将任务状态从 TODO 改为 IN_PROGRESS"))
                    .andExpect(jsonPath("$.data[0].detailJson")
                            .value("{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}"))
                    .andExpect(jsonPath("$.data[1].action").value("TASK_CREATED"));
        }

        @Test
        @DisplayName("完整链路：POST 创建 → PATCH 改状态 → GET 查询两条日志")
        void fullVerticalSlice_createPatchAndQuery() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("完整链路任务", memberUserId);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);
            taskMvc.perform(
                            patch("/api/teams/{teamId}/tasks/{taskId}/status", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"status\":\"IN_PROGRESS\"}"))
                    .andExpect(status().isOk());

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(2)))
                    .andExpect(jsonPath("$.data[0].actorName").value("lab4_member"))
                    .andExpect(jsonPath("$.data[1].actorName").value("lab4_admin"));
        }

        @Test
        @DisplayName("相同状态 PATCH 不产生额外日志")
        void patchSameStatus_doesNotAppendLog() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("状态不变", memberUserId);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);
            taskMvc.perform(
                            patch("/api/teams/{teamId}/tasks/{taskId}/status", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"status\":\"TODO\"}"))
                    .andExpect(status().isOk());

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(jsonPath("$.data", hasSize(1)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_CREATED"));
        }
    }

    @Nested
    @DisplayName("写入与查询一致性")
    class WriteReadConsistency {

        @Test
        @DisplayName("创建与状态变更日志均落库且可被 Service 层读取")
        void logsPersistedAndReadableByService() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("落库一致性", memberUserId);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);
            taskMvc.perform(
                            patch("/api/teams/{teamId}/tasks/{taskId}/status", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"status\":\"IN_PROGRESS\"}"))
                    .andExpect(status().isOk());

            var serviceLogs =
                    taskOperationLogService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            org.junit.jupiter.api.Assertions.assertEquals(2, serviceLogs.size());
            org.junit.jupiter.api.Assertions.assertEquals(2, teamTaskLogRepository.count());
        }
    }

    private long createTaskViaHttp(String title, Long assigneeId) throws Exception {
        String assigneeJson = assigneeId == null ? "null" : String.valueOf(assigneeId);
        String body =
                """
                {
                  "title": "%s",
                  "description": null,
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-12-31T23:59:59",
                  "assigneeId": %s
                }
                """
                        .formatted(title, assigneeJson);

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
}
