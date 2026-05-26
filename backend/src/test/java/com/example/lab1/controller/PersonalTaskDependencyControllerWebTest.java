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
import com.example.lab1.dto.PersonalDependencyVO;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.PersonalTaskDependencyService;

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

@WebMvcTest(controllers = PersonalTaskDependencyController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@DisplayName("PersonalTaskDependencyController Web 层测试")
class PersonalTaskDependencyControllerWebTest {

    private static final long USER_ID = 1L;
    private static final long TASK_A = 10L;
    private static final long TASK_B = 20L;

    @Autowired private MockMvc mockMvc;

    @MockBean private PersonalTaskDependencyService dependencyService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    @Nested
    @DisplayName("GET /api/tasks/{taskId}/dependencies")
    class ListEndpoint {

        @Test
        void returnsDependencyList() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            PersonalDependencyVO vo = sampleVo();
            when(dependencyService.listDependencies(USER_ID, TASK_A)).thenReturn(List.of(vo));

            mockMvc.perform(get("/api/tasks/{taskId}/dependencies", TASK_A))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data[0].dependsOnTaskId").value(TASK_B))
                    .andExpect(jsonPath("$.data[0].dependsOnTitle").value("前置"));

            verify(dependencyService).listDependencies(USER_ID, TASK_A);
        }
    }

    @Nested
    @DisplayName("POST /api/tasks/{taskId}/dependencies")
    class AddEndpoint {

        @Test
        void returnsNewEdgeId() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(dependencyService.addDependency(USER_ID, TASK_A, TASK_B)).thenReturn(99L);

            mockMvc.perform(
                            post("/api/tasks/{taskId}/dependencies", TASK_A)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.message").value("依赖添加成功"))
                    .andExpect(jsonPath("$.data.id").value(99));
        }

        @Test
        void missingDependsOnTaskId_returnsParamError() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            mockMvc.perform(
                            post("/api/tasks/{taskId}/dependencies", TASK_A)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{}"))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
        }

        @Test
        void cycle_returns40006() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(dependencyService.addDependency(eq(USER_ID), eq(TASK_A), eq(TASK_B)))
                    .thenThrow(new BusinessException(ErrorCode.DEPENDENCY_CYCLE, "添加依赖将导致环"));

            mockMvc.perform(
                            post("/api/tasks/{taskId}/dependencies", TASK_A)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content("{\"dependsOnTaskId\": %d}".formatted(TASK_B)))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_CYCLE));
        }
    }

    @Nested
    @DisplayName("DELETE /api/tasks/{taskId}/dependencies/{dependsOnTaskId}")
    class RemoveEndpoint {

        @Test
        void success_returnsMessage() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            mockMvc.perform(
                            delete(
                                    "/api/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                                    TASK_A,
                                    TASK_B))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.message").value("依赖删除成功"));

            verify(dependencyService).removeDependency(USER_ID, TASK_A, TASK_B);
        }

        @Test
        void notFound_returns60404() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            doThrow(new BusinessException(ErrorCode.DEPENDENCY_NOT_FOUND, "依赖关系不存在"))
                    .when(dependencyService)
                    .removeDependency(USER_ID, TASK_A, TASK_B);

            mockMvc.perform(
                            delete(
                                    "/api/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                                    TASK_A,
                                    TASK_B))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_NOT_FOUND));
        }
    }

    private static PersonalDependencyVO sampleVo() {
        PersonalDependencyVO vo = new PersonalDependencyVO();
        vo.setId(1L);
        vo.setTaskId(TASK_A);
        vo.setDependsOnTaskId(TASK_B);
        vo.setDependsOnTitle("前置");
        vo.setDependsOnStatus("TODO");
        vo.setCreatedAt(LocalDateTime.of(2026, 5, 1, 12, 0, 0));
        return vo;
    }
}
