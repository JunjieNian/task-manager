package com.example.lab1.controller;

import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamLifecycleService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.exception.BusinessException;

/**
 * {@link TeamLifecycleController} Web 层契约测试。
 */
@WebMvcTest(controllers = TeamLifecycleController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class TeamLifecycleControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TeamLifecycleService teamLifecycleService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    // ==================== POST /leave ====================

    @Test
    void leave_AsMember_Returns200() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(2L);

        mockMvc.perform(post("/api/teams/10/leave"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("已离开团队"));

        verify(teamLifecycleService).leaveTeam(10L, 2L);
    }

    @Test
    void leave_AsOwner_Returns403() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        doThrow(new BusinessException(ErrorCode.OWNER_CANNOT_LEAVE, "Owner cannot leave"))
                .when(teamLifecycleService).leaveTeam(10L, 1L);

        mockMvc.perform(post("/api/teams/10/leave"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(60308))
                .andExpect(jsonPath("$.message").value("Owner cannot leave"));
    }

    // ==================== POST /transfer-owner ====================

    @Test
    void transferOwner_Success_Returns200() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);

        String body = "{\"newOwnerUserId\": 2}";

        mockMvc.perform(post("/api/teams/10/transfer-owner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("所有权转让成功"));

        verify(teamLifecycleService).transferOwner(10L, 1L, 2L);
    }

    @Test
    void transferOwner_TargetNotAdmin_Returns400() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        doThrow(new BusinessException(ErrorCode.TRANSFER_TARGET_NOT_ADMIN, "目标不是 Admin"))
                .when(teamLifecycleService).transferOwner(eq(10L), eq(1L), anyLong());

        String body = "{\"newOwnerUserId\": 3}";

        mockMvc.perform(post("/api/teams/10/transfer-owner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(60309))
                .andExpect(jsonPath("$.message").value("目标不是 Admin"));
    }

    @Test
    void transferOwner_NonOwner_Returns403() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(2L);
        doThrow(new BusinessException(ErrorCode.REQUIRE_OWNER, "需要拥有者权限"))
                .when(teamLifecycleService).transferOwner(eq(10L), eq(2L), anyLong());

        String body = "{\"newOwnerUserId\": 1}";

        mockMvc.perform(post("/api/teams/10/transfer-owner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(60303))
                .andExpect(jsonPath("$.message").value("需要拥有者权限"));
    }

    @Test
    void transferOwner_MissingNewOwnerUserId_Returns400() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);

        String body = "{}";

        mockMvc.perform(post("/api/teams/10/transfer-owner")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    // ==================== DELETE /{teamId} ====================

    @Test
    void dissolve_Success_Returns200() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);

        mockMvc.perform(delete("/api/teams/10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("团队已解散"));

        verify(teamLifecycleService).dissolveTeam(10L, 1L);
    }

    @Test
    void dissolve_NonOwner_Returns403() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(2L);
        doThrow(new BusinessException(ErrorCode.REQUIRE_OWNER, "需要拥有者权限"))
                .when(teamLifecycleService).dissolveTeam(10L, 2L);

        mockMvc.perform(delete("/api/teams/10"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(60303))
                .andExpect(jsonPath("$.message").value("需要拥有者权限"));
    }

    @Test
    void dissolve_TeamNotFound_Returns404() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        doThrow(new BusinessException(ErrorCode.TEAM_NOT_FOUND, "团队不存在"))
                .when(teamLifecycleService).dissolveTeam(99L, 1L);

        mockMvc.perform(delete("/api/teams/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(60401))
                .andExpect(jsonPath("$.message").value("团队不存在"));
    }
}