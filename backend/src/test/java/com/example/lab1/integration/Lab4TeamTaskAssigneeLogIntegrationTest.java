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
 * Lab4-final：团队任务负责人变更（{@code TASK_ASSIGNEE_CHANGED}）集成与越权测试。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4-final 团队任务负责人变更日志 — 集成/越权")
class Lab4TeamTaskAssigneeLogIntegrationTest {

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
    private long otherMemberUserId;
    private long outsiderUserId;

    @BeforeEach
    void seed() {
        teamTaskLogRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        adminUserId = userRepository.save(user("assign_admin")).getId();
        memberUserId = userRepository.save(user("assign_member_a")).getId();
        otherMemberUserId = userRepository.save(user("assign_member_b")).getId();
        outsiderUserId = userRepository.save(user("assign_outsider")).getId();

        Team team = new Team();
        team.setName("assignee-log-team");
        teamId = teamRepository.save(team).getId();

        saveMember(adminUserId, TeamRole.ADMIN);
        saveMember(memberUserId, TeamRole.MEMBER);
        saveMember(otherMemberUserId, TeamRole.MEMBER);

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
    @DisplayName("功能正确性 — TC-12")
    class FunctionalCorrectness {

        @Test
        void tc12_reassignViaPut_memberQueriesAssigneeChangedLog() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("TC-12 任务", memberUserId);

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(
                                            putBody(
                                                    "TC-12 任务",
                                                    otherMemberUserId)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("更新成功"));

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(2)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_ASSIGNEE_CHANGED"))
                    .andExpect(jsonPath("$.data[0].summary")
                            .value("将任务负责人从 assign_member_a 改为 assign_member_b"))
                    .andExpect(jsonPath("$.data[0].detailJson")
                            .value(
                                    "{\"oldAssigneeId\":"
                                            + memberUserId
                                            + ",\"newAssigneeId\":"
                                            + otherMemberUserId
                                            + ",\"oldAssigneeName\":\"assign_member_a\",\"newAssigneeName\":\"assign_member_b\"}"))
                    .andExpect(jsonPath("$.data[1].action").value("TASK_CREATED"));
        }

        @Test
        void unassignViaService_persistsAssigneeChangedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("取消指派", memberUserId));

            TeamTaskRequest req = sampleRequest("取消指派", null);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_ASSIGNEE_CHANGED)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            entity -> {
                                assertEquals("将任务负责人从 assign_member_a 改为 未指派", entity.getSummary());
                                assertThat(entity.getDetailJson()).contains("\"newAssigneeId\":null");
                            });
        }

        @Test
        void assigneeAndTitleChange_appendsBothLogTypes() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("组合变更", null));

            TeamTaskRequest req = sampleRequest("新标题", memberUserId);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_ASSIGNEE_CHANGED)
                    .hasSize(1);
            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_UPDATED)
                    .hasSize(1);
            assertEquals(3, teamTaskLogRepository.count());
        }

        @Test
        void tc12_logActorIsAdminWhoPerformedReassign() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("操作人快照", memberUserId);

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(putBody("操作人快照", otherMemberUserId)))
                    .andExpect(status().isOk());

            logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].action").value("TASK_ASSIGNEE_CHANGED"))
                    .andExpect(jsonPath("$.data[0].actorId").value((int) adminUserId))
                    .andExpect(jsonPath("$.data[0].actorName").value("assign_admin"));
        }
    }

    @Nested
    @DisplayName("边界与异常")
    class BoundaryAndErrors {

        @Test
        void sameAssigneePut_doesNotAppendAssigneeLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("不变", memberUserId));

            TeamTaskRequest req = sampleRequest("不变", memberUserId);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            assertEquals(1, teamTaskLogRepository.count());
        }

        @Test
        void memberPutReassignForbidden_noAssigneeLogAppended() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("成员不可改负责人", memberUserId);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(putBody("成员不可改负责人", otherMemberUserId)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN))
                    .andExpect(jsonPath("$.message").value("需要管理员或拥有者权限"))
                    .andExpect(jsonPath("$.data").value(nullValue()));

            assertEquals(1, teamTaskLogRepository.count());
        }

        @Test
        void outsiderPutReassignForbidden_noAssigneeLogAppended() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("局外人不可改", memberUserId);

            when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(putBody("局外人不可改", otherMemberUserId)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.message").value("您不是该团队成员"))
                    .andExpect(jsonPath("$.data").value(nullValue()));

            assertEquals(1, teamTaskLogRepository.count());
        }

        @Test
        void putInvalidAssignee_returnsBadRequestWithoutAssigneeLog() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("非法指派", memberUserId);

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, taskId)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(putBody("非法指派", outsiderUserId)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.message").value("指派对象不是该团队成员"))
                    .andExpect(jsonPath("$.data").value(nullValue()));

            assertEquals(1, teamTaskLogRepository.count());
            assertEquals(TaskLogAction.TASK_CREATED, teamTaskLogRepository.findAll().get(0).getAction());
        }

        @Test
        void nonExistentTaskId_returnsNotFoundWithoutAssigneeLog() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            createTaskViaHttp("占位", memberUserId);

            taskMvc.perform(
                            put("/api/teams/{teamId}/tasks/{taskId}", teamId, 999_999L)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(putBody("不存在", otherMemberUserId)))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                    .andExpect(jsonPath("$.message").value("团队任务不存在"))
                    .andExpect(jsonPath("$.data").value(nullValue()));

            assertEquals(1, teamTaskLogRepository.count());
        }

        @Test
        void outsiderCannotReadAssigneeChangeLogs() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = createTaskViaHttp("越权读日志", memberUserId);

            TeamTaskRequest req = sampleRequest("越权读日志", otherMemberUserId);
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
        @org.junit.jupiter.api.Disabled("红灯：负责人变更日志写入失败时 PUT 更新应整笔回滚")
        void assigneeLogWriteFails_shouldRollbackAssigneeChange() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("回滚", null));

            TeamTaskRequest req = sampleRequest("回滚", memberUserId);
            req.setStatus(TeamTask.Status.TODO);
            teamTaskService.updateTask(adminUserId, teamId, taskId, req);

            TeamTask persisted = teamTaskRepository.findById(taskId).orElseThrow();
            assertEquals(null, persisted.getAssigneeId());
        }

        @Test
        @org.junit.jupiter.api.Disabled("红灯：成员离队自动 unassign 应写入 TASK_ASSIGNEE_CHANGED")
        void memberLeaveAutoUnassign_shouldWriteAssigneeChangedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("离队", memberUserId));
            assertEquals(1, teamTaskLogRepository.count());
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

    private static String putBody(String title, Long assigneeId) {
        String assigneeJson = assigneeId == null ? "null" : String.valueOf(assigneeId);
        return """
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
