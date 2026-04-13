package com.example.lab1.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamTaskService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@link TeamTaskController} Web 层契约与全局异常处理（不连真实数据库）。
 */
@WebMvcTest(controllers = TeamTaskController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class TeamTaskControllerWebTest {

    private static final long USER_ID = 1L;
    private static final long TEAM_ID = 100L;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TeamTaskService teamTaskService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    @Test
    void listReturnsTeamTaskVos() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        TeamTaskVO vo = sampleVo(1L, "团队任务一");
        when(teamTaskService.listTasks(USER_ID, TEAM_ID)).thenReturn(List.of(vo));

        mockMvc.perform(get("/api/teams/{teamId}/tasks", TEAM_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("success"))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].teamId").value(TEAM_ID))
                .andExpect(jsonPath("$.data[0].title").value("团队任务一"))
                .andExpect(jsonPath("$.data[0].status").value("TODO"));

        verify(teamTaskService).listTasks(USER_ID, TEAM_ID);
    }

    @Test
    void listEmpty_returnsEmptyArray() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.listTasks(USER_ID, TEAM_ID)).thenReturn(List.of());

        mockMvc.perform(get("/api/teams/{teamId}/tasks", TEAM_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void listNotTeamMember_returns60301() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.listTasks(USER_ID, TEAM_ID))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        mockMvc.perform(get("/api/teams/{teamId}/tasks", TEAM_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.message").value("您不是该团队成员"));
    }

    @Test
    void getByIdReturnsTeamTaskVo() throws Exception {
        long taskId = 50L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        TeamTaskVO vo = sampleVo(taskId, "详情任务");
        when(teamTaskService.getTask(USER_ID, TEAM_ID, taskId)).thenReturn(vo);

        mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(taskId))
                .andExpect(jsonPath("$.data.title").value("详情任务"));

        verify(teamTaskService).getTask(USER_ID, TEAM_ID, taskId);
    }

    @Test
    void getByIdNotFound_returns60402() throws Exception {
        long taskId = 99L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.getTask(USER_ID, TEAM_ID, taskId))
                .thenThrow(new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));

        mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                .andExpect(jsonPath("$.message").value("团队任务不存在"));
    }

    @Test
    void getByIdNotTeamMember_returns60301() throws Exception {
        long taskId = 50L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.getTask(USER_ID, TEAM_ID, taskId))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.message").value("您不是该团队成员"));
    }

    private static TeamTaskVO sampleVo(long id, String title) {
        return TeamTaskVO.fromEntity(sampleTaskEntity(id, title));
    }

    private static TeamTask sampleTaskEntity(long id, String title) {
        TeamTask t = new TeamTask();
        t.setId(id);
        t.setTeamId(TEAM_ID);
        t.setCreatorId(USER_ID);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(TeamTask.Status.TODO);
        t.setPriority(TeamTask.Priority.MEDIUM);
        t.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0, 0));
        t.setCreatedAt(LocalDateTime.of(2026, 5, 1, 10, 0, 0));
        t.setUpdatedAt(LocalDateTime.of(2026, 5, 2, 10, 0, 0));
        return t;
    }
}
