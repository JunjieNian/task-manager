package com.example.lab1.exception;

import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

/**
 * 验证 {@link GlobalExceptionHandler} 将各类异常映射为统一 {@code Result} 且 HTTP 状态码与业务语义一致（E3）。
 */
class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc =
                MockMvcBuilders.standaloneSetup(new ExceptionProbeController())
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
    }

    @Test
    void businessException_notTeamMember_returns403() throws Exception {
        mockMvc.perform(get("/__probe/business-forbidden"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.message").value("probe"))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void businessException_teamTaskNotFound_returns404() throws Exception {
        mockMvc.perform(get("/__probe/business-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND));
    }

    @Test
    void businessException_lab1NotFound_returns404() throws Exception {
        mockMvc.perform(get("/__probe/business-lab1-not-found"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND));
    }

    @Test
    void businessException_assigneeNotMember_returns400() throws Exception {
        mockMvc.perform(get("/__probe/business-bad-request"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER));
    }

    @Test
    void businessException_alreadyMember_returns409() throws Exception {
        mockMvc.perform(get("/__probe/business-conflict"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value(ErrorCode.ALREADY_MEMBER));
    }

    @Test
    void businessException_unknownCode_returns400() throws Exception {
        mockMvc.perform(get("/__probe/business-unknown-code"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(99999));
    }

    @Test
    void authenticationException_returns401() throws Exception {
        mockMvc.perform(get("/__probe/auth"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED));
    }

    @Test
    void jwtException_returns401() throws Exception {
        mockMvc.perform(get("/__probe/jwt"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value(ErrorCode.UNAUTHORIZED));
    }

    @Test
    void accessDenied_returns403() throws Exception {
        mockMvc.perform(get("/__probe/access-denied"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.FORBIDDEN));
    }

    @Test
    void methodArgumentNotValid_returns400WithFieldDetails() throws Exception {
        String body = "{\"title\":\"\"}";
        mockMvc.perform(
                        post("/__probe/valid-body")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数校验失败"))
                .andExpect(jsonPath("$.data.title").isNotEmpty());
    }

    @Test
    void httpMessageNotReadable_returns400() throws Exception {
        mockMvc.perform(
                        post("/__probe/team-task-body")
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数格式不正确"));
    }

    @Test
    void constraintViolation_returns400WithValidationMessage() throws Exception {
        mockMvc.perform(get("/__probe/constraint-violation"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数校验失败"));
    }

    @Test
    void genericException_returns500() throws Exception {
        mockMvc.perform(get("/__probe/generic"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value(ErrorCode.SERVER_ERROR));
    }
}
