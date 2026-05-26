package com.example.lab1.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamTaskDependencyService;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(controllers = TeamTaskDependencyController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@DisplayName("TeamTaskDependencyController 鲁棒性 / 红灯测试")
class TeamTaskDependencyControllerRobustnessRedLightTest {

    private static final long TEAM_ID = 100L;
    private static final long ADMIN_ID = 1L;
    private static final long TASK_A = 10L;
    private static final long TASK_B = 20L;

    @Autowired private MockMvc mockMvc;

    @MockBean private TeamTaskDependencyService teamTaskDependencyService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    @Test
    void post_invalidJson_returnsParamError() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

        mockMvc.perform(
                        post(
                                        "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                        TEAM_ID,
                                        TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
    }

    @Test
    void post_nonPositiveDependsOnTaskId_returnsParamError() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

        mockMvc.perform(
                        post(
                                        "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                        TEAM_ID,
                                        TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
    }

    @Test
    void post_notSameScope_returns60307() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
        when(teamTaskDependencyService.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                .thenThrow(
                        new BusinessException(
                                ErrorCode.DEPENDENCY_NOT_SAME_SCOPE, "不能依赖其他团队的任务"));

        mockMvc.perform(
                        post(
                                        "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                        TEAM_ID,
                                        TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_NOT_SAME_SCOPE));
    }

    @Test
    void post_teamTaskNotFound_returns60402() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
        when(teamTaskDependencyService.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                .thenThrow(
                        new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));

        mockMvc.perform(
                        post(
                                        "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                        TEAM_ID,
                                        TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND));
    }

    @Test
    void post_duplicateEdge_returnsConflict() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
        when(teamTaskDependencyService.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                .thenThrow(new BusinessException(ErrorCode.CONFLICT, "该依赖关系已存在"));

        mockMvc.perform(
                        post(
                                        "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                        TEAM_ID,
                                        TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.CONFLICT));
    }

    @Test
    @Disabled("红灯：未登录时由 Security 返回 401，WebMvcTest 已关闭 Filter，待 Security 集成测启用")
    void unauthenticated_returns401() throws Exception {
        mockMvc.perform(
                        post(
                                "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                TEAM_ID,
                                TASK_A))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void invalidPathIds_returnsParamError() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
        mockMvc.perform(
                        post("/api/teams/0/tasks/0/dependencies")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
    }
}
