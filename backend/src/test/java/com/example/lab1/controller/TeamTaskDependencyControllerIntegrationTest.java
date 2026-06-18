package com.example.lab1.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;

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
 * Controller + Service + 真实 {@link TeamPermissionServiceImpl}：H2 落库 + standalone MockMvc。
 */
@DataJpaTest
@Import({
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("TeamTaskDependencyController 集成测试（H2 + MockMvc）")
class TeamTaskDependencyControllerIntegrationTest {

    private static final long ADMIN_ID = 1L;
    private static final long MEMBER_ID = 2L;
    private static final long OUTSIDER_ID = 99L;

    @Autowired private TeamTaskDependencyServiceImpl service;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskDependencyRepository dependencyRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;

    @MockBean private CurrentUserIdProvider currentUserIdProvider;
    @MockBean private ActivityLogService activityLogService;

    private MockMvc mockMvc;
    private long teamId;
    private long taskA;
    private long taskB;

    @BeforeEach
    void seedAndMvc() {
        dependencyRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();

        Team team = new Team();
        team.setName("test-team");
        teamId = teamRepository.save(team).getId();

        saveMember(teamId, ADMIN_ID, TeamRole.ADMIN);
        saveMember(teamId, MEMBER_ID, TeamRole.MEMBER);

        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

        TeamTaskDependencyController controller =
                new TeamTaskDependencyController(service, currentUserIdProvider);
        mockMvc =
                MockMvcBuilders.standaloneSetup(controller)
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();

        taskA = teamTaskRepository.save(newTeamTask("Ctrl-A")).getId();
        taskB = teamTaskRepository.save(newTeamTask("Ctrl-B")).getId();
    }

    @Nested
    @DisplayName("三端点功能")
    class Endpoints {

        @Test
        void admin_postThenGetThenDelete_fullFlow() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            teamId,
                                            taskA)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(taskB)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.id").isNumber());

            mockMvc.perform(
                            get(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                    teamId,
                                    taskA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.length()").value(1))
                    .andExpect(jsonPath("$.data[0].dependsOnTitle").value("Ctrl-B"));

            mockMvc.perform(
                            delete(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                                    teamId,
                                    taskA,
                                    taskB))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.message").value("依赖删除成功"));

            mockMvc.perform(
                            get(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                    teamId,
                                    taskA))
                    .andExpect(jsonPath("$.data.length()").value(0));
        }

        @Test
        void postCycle_returnsDependencyCycle() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            teamId,
                                            taskB)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(taskA)))
                    .andExpect(status().isOk());

            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            teamId,
                                            taskA)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(taskB)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_CYCLE));
        }
    }

    @Nested
    @DisplayName("requireMembership / requireAdmin")
    class Permissions {

        @Test
        void member_canList_afterAdminAdds() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            teamId,
                                            taskA)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(taskB)))
                    .andExpect(status().isOk());

            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            mockMvc.perform(
                            get(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                    teamId,
                                    taskA))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.length()").value(1));
        }

        @Test
        void member_post_returnsRequireAdmin() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);

            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            teamId,
                                            taskA)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(taskB)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN));
        }

        @Test
        void member_delete_returnsRequireAdmin() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            teamId,
                                            taskA)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(taskB)))
                    .andExpect(status().isOk());

            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            mockMvc.perform(
                            delete(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                                    teamId,
                                    taskA,
                                    taskB))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN));
        }

        @Test
        void nonMember_list_returnsNotTeamMember() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(OUTSIDER_ID);

            mockMvc.perform(
                            get(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                    teamId,
                                    taskA))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER));
        }
    }

    private void saveMember(long teamId, long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    private TeamTask newTeamTask(String title) {
        TeamTask task = new TeamTask();
        task.setTeamId(teamId);
        task.setCreatorId(ADMIN_ID);
        task.setTitle(title);
        task.setStatus(TeamTask.Status.TODO);
        task.setPriority(TeamTask.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }
}
