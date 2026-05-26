package com.example.lab1.controller;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamDependencyVO;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamTaskDependencyService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

@WebMvcTest(controllers = TeamTaskDependencyController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@DisplayName("TeamTaskDependencyController Web 层测试")
class TeamTaskDependencyControllerWebTest {

    private static final long TEAM_ID = 100L;
    private static final long ADMIN_ID = 1L;
    private static final long MEMBER_ID = 2L;
    private static final long TASK_A = 10L;
    private static final long TASK_B = 20L;

    @Autowired private MockMvc mockMvc;

    @MockBean private TeamTaskDependencyService teamTaskDependencyService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    @Nested
    @DisplayName("GET /api/teams/{teamId}/tasks/{taskId}/dependencies")
    class ListEndpoint {

        @Test
        void returnsDependencyList() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            TeamDependencyVO vo = sampleVo();
            when(teamTaskDependencyService.listDependencies(MEMBER_ID, TEAM_ID, TASK_A))
                    .thenReturn(List.of(vo));

            mockMvc.perform(
                            get(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                    TEAM_ID,
                                    TASK_A))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data[0].teamId").value(TEAM_ID))
                    .andExpect(jsonPath("$.data[0].dependsOnTaskId").value(TASK_B))
                    .andExpect(jsonPath("$.data[0].dependsOnTitle").value("前置"));

            verify(teamTaskDependencyService).listDependencies(MEMBER_ID, TEAM_ID, TASK_A);
        }
    }

    @Nested
    @DisplayName("POST /api/teams/{teamId}/tasks/{taskId}/dependencies")
    class AddEndpoint {

        @Test
        void returnsNewEdgeId() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamTaskDependencyService.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(99L);

            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            TEAM_ID,
                                            TASK_A)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.message").value("依赖添加成功"))
                    .andExpect(jsonPath("$.data.id").value(99));
        }

        @Test
        void missingDependsOnTaskId_returnsParamError() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            TEAM_ID,
                                            TASK_A)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
        }

        @Test
        void cycle_returns60306() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamTaskDependencyService.addDependency(
                            eq(ADMIN_ID), eq(TEAM_ID), eq(TASK_A), eq(TASK_B)))
                    .thenThrow(new BusinessException(ErrorCode.DEPENDENCY_CYCLE, "添加依赖将导致环"));

            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            TEAM_ID,
                                            TASK_A)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_CYCLE));
        }
    }

    @Nested
    @DisplayName("DELETE /api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}")
    class RemoveEndpoint {

        @Test
        void success_returnsMessage() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

            mockMvc.perform(
                            delete(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                                    TEAM_ID,
                                    TASK_A,
                                    TASK_B))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.message").value("依赖删除成功"));

            verify(teamTaskDependencyService)
                    .removeDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B);
        }

        @Test
        void notFound_returns60404() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            doThrow(new BusinessException(ErrorCode.DEPENDENCY_NOT_FOUND, "依赖关系不存在"))
                    .when(teamTaskDependencyService)
                    .removeDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B);

            mockMvc.perform(
                            delete(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                                    TEAM_ID,
                                    TASK_A,
                                    TASK_B))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("权限 requireMembership / requireAdmin（经 Service 抛出）")
    class Permissions {

        @Test
        void list_nonMember_returns60301() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(99L);
            when(teamTaskDependencyService.listDependencies(99L, TEAM_ID, TASK_A))
                    .thenThrow(
                            new BusinessException(
                                    ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

            mockMvc.perform(
                            get(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                    TEAM_ID,
                                    TASK_A))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER));
        }

        @Test
        void add_member_returns60302() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            when(teamTaskDependencyService.addDependency(MEMBER_ID, TEAM_ID, TASK_A, TASK_B))
                    .thenThrow(
                            new BusinessException(
                                    ErrorCode.REQUIRE_ADMIN, "需要管理员或拥有者权限"));

            mockMvc.perform(
                            post(
                                            "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                            TEAM_ID,
                                            TASK_A)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN));
        }

        @Test
        void remove_member_returns60302() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            doThrow(
                            new BusinessException(
                                    ErrorCode.REQUIRE_ADMIN, "需要管理员或拥有者权限"))
                    .when(teamTaskDependencyService)
                    .removeDependency(MEMBER_ID, TEAM_ID, TASK_A, TASK_B);

            mockMvc.perform(
                            delete(
                                    "/api/teams/{teamId}/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                                    TEAM_ID,
                                    TASK_A,
                                    TASK_B))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN));
        }
    }

    private static TeamDependencyVO sampleVo() {
        TeamDependencyVO vo = new TeamDependencyVO();
        vo.setId(1L);
        vo.setTeamId(TEAM_ID);
        vo.setTaskId(TASK_A);
        vo.setDependsOnTaskId(TASK_B);
        vo.setDependsOnTitle("前置");
        vo.setDependsOnStatus("TODO");
        vo.setCreatedAt(LocalDateTime.of(2026, 5, 1, 12, 0, 0));
        return vo;
    }
}
