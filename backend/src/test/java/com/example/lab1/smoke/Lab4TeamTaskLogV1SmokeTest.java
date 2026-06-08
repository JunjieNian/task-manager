package com.example.lab1.smoke;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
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
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * Lab4 第一版全局冒烟：创建写日志 → 改状态写日志 → GET 查询 + 越权拒绝。
 * <p>
 * 运行：{@code mvn -Dtest=Lab4TeamTaskLogV1SmokeTest test}
 * 或：{@code mvn -Dgroups=smoke test}（若 Surefire 配置了 groups）
 */
@Tag("smoke")
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4 v1 团队任务操作日志 — 冒烟测试")
class Lab4TeamTaskLogV1SmokeTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;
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
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        adminUserId = userRepository.save(user("smoke_admin")).getId();
        memberUserId = userRepository.save(user("smoke_member")).getId();
        outsiderUserId = userRepository.save(user("smoke_outsider")).getId();

        Team team = new Team();
        team.setName("lab4-smoke-team");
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

    @Test
    @DisplayName("Lab4 v1 冒烟：创建 → 改状态 → 查询日志 → 越权拒绝")
    void smoke_createStatusChangeQueryAndDenyOutsider() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

        MvcResult createResult =
                taskMvc.perform(
                                post("/api/teams/{teamId}/tasks", teamId)
                                        .contentType(MediaType.APPLICATION_JSON)
                                        .content(createTaskJson("冒烟任务", memberUserId)))
                        .andExpect(status().isOk())
                        .andExpect(jsonPath("$.code").value(0))
                        .andExpect(jsonPath("$.data.id").isNumber())
                        .andReturn();

        long taskId = parseTaskId(createResult.getResponse().getContentAsString());

        when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

        logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(1)))
                .andExpect(jsonPath("$.data[0].action").value("TASK_CREATED"));

        taskMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", teamId, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk());

        logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data", hasSize(2)))
                .andExpect(jsonPath("$.data[0].action").value("TASK_STATUS_CHANGED"))
                .andExpect(jsonPath("$.data[1].action").value("TASK_CREATED"));

        when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

        logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER));
    }

    private static long parseTaskId(String json) {
        int idx = json.indexOf("\"id\":");
        if (idx < 0) {
            throw new IllegalStateException("missing id in: " + json);
        }
        int start = idx + 5;
        int end = start;
        while (end < json.length() && Character.isDigit(json.charAt(end))) {
            end++;
        }
        return Long.parseLong(json.substring(start, end));
    }

    private static String createTaskJson(String title, long assigneeId) {
        return """
                {
                  "title": "%s",
                  "description": null,
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-12-31T23:59:59",
                  "assigneeId": %d
                }
                """
                .formatted(title, assigneeId);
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
