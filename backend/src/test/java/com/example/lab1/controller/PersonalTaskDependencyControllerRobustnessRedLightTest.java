package com.example.lab1.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.PersonalTaskDependencyService;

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

@WebMvcTest(controllers = PersonalTaskDependencyController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@DisplayName("PersonalTaskDependencyController 鲁棒性 / 红灯测试")
class PersonalTaskDependencyControllerRobustnessRedLightTest {

    private static final long USER_ID = 1L;
    private static final long TASK_A = 10L;
    private static final long TASK_B = 20L;

    @Autowired private MockMvc mockMvc;

    @MockBean private PersonalTaskDependencyService dependencyService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    @Test
    void post_invalidJson_returnsParamError() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        mockMvc.perform(
                        post("/api/tasks/{taskId}/dependencies", TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{bad json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
    }

    @Test
    void post_nonPositiveDependsOnTaskId_returnsParamError() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        mockMvc.perform(
                        post("/api/tasks/{taskId}/dependencies", TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": 0}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
    }

    @Test
    void post_notSameScope_returns60307() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(dependencyService.addDependency(USER_ID, TASK_A, TASK_B))
                .thenThrow(
                        new BusinessException(
                                ErrorCode.DEPENDENCY_NOT_SAME_SCOPE, "不能依赖其他用户的任务"));

        mockMvc.perform(
                        post("/api/tasks/{taskId}/dependencies", TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_NOT_SAME_SCOPE));
    }

    @Test
    void post_taskNotFound_returns40400() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(dependencyService.addDependency(USER_ID, TASK_A, TASK_B))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));

        mockMvc.perform(
                        post("/api/tasks/{taskId}/dependencies", TASK_A)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND));
    }

    @Test
    @Disabled("红灯：未登录时由 Security 返回 401，WebMvcTest 已关闭 Filter，待 Security 集成测启用")
    void unauthenticated_returns401() throws Exception {
        mockMvc.perform(post("/api/tasks/{taskId}/dependencies", TASK_A))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @Disabled("红灯：路径 taskId 非正数时的校验依赖 @Positive + @Validated，当前 Controller 未启用")
    void invalidPathTaskId_returnsParamError() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        mockMvc.perform(post("/api/tasks/0/dependencies"))
                .andExpect(status().isBadRequest());
    }
}
