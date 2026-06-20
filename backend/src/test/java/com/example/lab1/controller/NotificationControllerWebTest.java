package com.example.lab1.controller;

import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.dto.NotificationVO;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.NotificationService;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

@WebMvcTest(controllers = NotificationController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class NotificationControllerWebTest {

    private static final long USER_ID = 1L;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private NotificationService notificationService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    @Test
    void list_returnsCurrentUserNotifications() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        NotificationVO vo = new NotificationVO();
        vo.setId(7L);
        vo.setMessage("成员已离队");
        when(notificationService.listForUser(USER_ID, true, 5)).thenReturn(List.of(vo));

        mockMvc.perform(get("/api/notifications").param("unreadOnly", "true").param("limit", "5"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data[0].id").value(7))
                .andExpect(jsonPath("$.data[0].message").value("成员已离队"));

        verify(notificationService).listForUser(USER_ID, true, 5);
    }

    @Test
    void unreadCount_returnsCurrentUserCount() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(notificationService.countUnread(USER_ID)).thenReturn(3L);

        mockMvc.perform(get("/api/notifications/unread-count"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data").value(3));
    }

    @Test
    void markRead_delegatesToCurrentUser() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doNothing().when(notificationService).markRead(USER_ID, 8L);

        mockMvc.perform(post("/api/notifications/{id}/read", 8L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(notificationService).markRead(USER_ID, 8L);
    }

    @Test
    void markAllRead_delegatesToCurrentUser() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doNothing().when(notificationService).markAllRead(USER_ID);

        mockMvc.perform(post("/api/notifications/read-all"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        verify(notificationService).markAllRead(USER_ID);
    }
}
