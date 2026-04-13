package com.example.lab1.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.dto.MyTaskItemVO;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.MyTaskQueryService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.List;

/** {@link MyTaskController} Web 层契约（MockMvc，不连库）。 */
@WebMvcTest(controllers = MyTaskController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class MyTaskControllerWebTest {

    private static final long USER_ID = 7L;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private MyTaskQueryService myTaskQueryService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    @Test
    void listEmpty_returnsSuccessWithEmptyData() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(myTaskQueryService.listMyTasks(USER_ID)).thenReturn(List.of());

        mockMvc.perform(get("/api/my-tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("success"))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", hasSize(0)));

        verify(myTaskQueryService).listMyTasks(USER_ID);
    }

    @Test
    void listReturnsMyTaskItems() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        MyTaskItemVO vo = new MyTaskItemVO();
        vo.setTaskId(11L);
        vo.setTeamId(100L);
        vo.setTeamName("研发一组");
        vo.setTitle("接口联调");
        vo.setStatus(TeamTask.Status.IN_PROGRESS);
        vo.setPriority(TeamTask.Priority.HIGH);
        vo.setDueAt(LocalDateTime.of(2026, 6, 20, 18, 0, 0));
        when(myTaskQueryService.listMyTasks(USER_ID)).thenReturn(List.of(vo));

        mockMvc.perform(get("/api/my-tasks"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].taskId").value(11))
                .andExpect(jsonPath("$.data[0].teamId").value(100))
                .andExpect(jsonPath("$.data[0].teamName").value("研发一组"))
                .andExpect(jsonPath("$.data[0].title").value("接口联调"))
                .andExpect(jsonPath("$.data[0].status").value("IN_PROGRESS"));

        verify(myTaskQueryService).listMyTasks(USER_ID);
    }
}
