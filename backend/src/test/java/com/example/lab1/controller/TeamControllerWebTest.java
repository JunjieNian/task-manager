package com.example.lab1.controller;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamMemberVO;
import com.example.lab1.dto.TeamVO;
import com.example.lab1.dto.UpdateTeamMemberRoleRequest;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamLifecycleService;
import com.example.lab1.service.TeamService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * {@link TeamController} Web 层契约测试（Lab3 补全）。
 */
@WebMvcTest(controllers = TeamController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class TeamControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TeamService teamService;

    @MockBean
    private TeamLifecycleService teamLifecycleService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    // ---------- GET /api/teams ----------

    @Test
    void listTeams_ShouldReturn200() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        when(teamService.listTeams(1L)).thenReturn(List.of());

        mockMvc.perform(get("/api/teams"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray());
    }

    // ---------- POST /api/teams ----------

    @Test
    void createTeam_Valid_ShouldReturn200() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        when(teamService.createTeam(eq(1L), any())).thenReturn(10L);

        String body = "{\"name\": \"新团队\"}";

        mockMvc.perform(post("/api/teams")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.teamId").value(10));
    }

    @Test
    void createTeam_NameBlank_ShouldReturn400() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);

        String body = "{\"name\": \"\"}";

        mockMvc.perform(post("/api/teams")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }

    // ---------- POST /api/teams/{teamId}/members ----------

    @Test
    void addMember_WhenNotOwner_ShouldReturn403() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(2L);
        doThrow(new BusinessException(ErrorCode.REQUIRE_OWNER, "需要拥有者权限"))
                .when(teamService).addMember(eq(2L), eq(10L), any());

        String body = "{\"userId\": 3, \"role\": \"MEMBER\"}";

        mockMvc.perform(post("/api/teams/10/members")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(60303))
                .andExpect(jsonPath("$.message").value("需要拥有者权限"));
    }

    // ---------- PUT /api/teams/{teamId}/members/{userId}/role ----------

    @Test
    void updateMemberRole_RoleNull_ShouldReturn400() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);

        // role 缺失或为 null，触发 @NotNull 校验
        String body = "{}";

        mockMvc.perform(put("/api/teams/10/members/2/role")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000));
    }
}