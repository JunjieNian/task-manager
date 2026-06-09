package com.example.lab1.integration;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.controller.TeamTaskLogController;
import com.example.lab1.dto.TeamTaskRequest;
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
 * Lab4 第一版越权测试：非团队成员不得读取团队任务操作日志（TC-14 等）。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4 v1 团队任务操作日志 — 越权测试")
class Lab4TeamTaskLogV1UnauthorizedAccessTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private MockMvc logMvc;

    private long teamId;
    private long otherTeamId;
    private long adminUserId;
    private long memberUserId;
    private long outsiderUserId;
    private long otherTeamMemberUserId;

    @BeforeEach
    void seed() {
        teamTaskLogRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        adminUserId = userRepository.save(user("auth_admin")).getId();
        memberUserId = userRepository.save(user("auth_member")).getId();
        outsiderUserId = userRepository.save(user("auth_outsider")).getId();
        otherTeamMemberUserId = userRepository.save(user("other_team_member")).getId();

        Team team = new Team();
        team.setName("auth-team-a");
        teamId = teamRepository.save(team).getId();

        Team otherTeam = new Team();
        otherTeam.setName("auth-team-b");
        otherTeamId = teamRepository.save(otherTeam).getId();

        saveMember(teamId, adminUserId, TeamRole.ADMIN);
        saveMember(teamId, memberUserId, TeamRole.MEMBER);
        saveMember(otherTeamId, otherTeamMemberUserId, TeamRole.MEMBER);

        logMvc =
                MockMvcBuilders.standaloneSetup(
                                new TeamTaskLogController(taskOperationLogService, currentUserIdProvider))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
    }

    @Test
    @DisplayName("TC-14: 非团队成员查询日志返回 403，响应体不含日志数据")
    void tc14_outsiderCannotQueryTeamTaskLogs() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
        long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("TC-14 任务"));

        when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

        logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.message").value("您不是该团队成员"))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    @DisplayName("他团队成员无法读取本团队任务日志")
    void memberOfOtherTeam_cannotQueryLogs() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
        long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("团队 A 任务"));

        when(currentUserIdProvider.currentUserId()).thenReturn(otherTeamMemberUserId);

        logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    @DisplayName("本团队成员使用他团队 taskId 查询返回 404，不泄露日志")
    void crossTeamTaskId_returnsNotFoundWithoutDataLeak() throws Exception {
        TeamTask otherTask = new TeamTask();
        otherTask.setTeamId(otherTeamId);
        otherTask.setCreatorId(otherTeamMemberUserId);
        otherTask.setTitle("团队 B 任务");
        otherTask.setStatus(TeamTask.Status.TODO);
        otherTask.setPriority(TeamTask.Priority.MEDIUM);
        otherTask.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        long otherTaskId = teamTaskRepository.save(otherTask).getId();

        when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
        teamTaskService.createTask(adminUserId, teamId, sampleRequest("团队 A 有日志"));

        when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

        logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, otherTaskId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    @DisplayName("非成员即使知道 taskId 也无法通过 GET 推断日志内容")
    void outsiderWithKnownTaskId_getsForbiddenOnly() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
        long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("敏感日志任务"));

        org.junit.jupiter.api.Assertions.assertEquals(1, teamTaskLogRepository.count());

        when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

        logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    @DisplayName("非成员访问不存在团队时返回 TEAM_NOT_FOUND")
    void outsiderOnNonExistentTeam_returnsTeamNotFound() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

        logMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", 999_999L, 1L))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_NOT_FOUND))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    private void saveMember(long targetTeamId, long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(targetTeamId);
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
