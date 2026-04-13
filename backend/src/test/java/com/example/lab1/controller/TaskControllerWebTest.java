package com.example.lab1.controller;

import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.PageResult;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.dto.TaskVO;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TaskService;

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

/**
 * 任务接口 Web 层契约与全局异常处理联调（不连真实数据库）。
 */
@WebMvcTest(controllers = TaskController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class TaskControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskService taskService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    @Test
    void listReturnsPageResult() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        TaskVO vo = sampleVo(1L);
        PageResult<TaskVO> page = new PageResult<>(List.of(vo), 1, 1, 10);
        when(taskService.listTasks(eq(1L), eq(1), eq(10), isNull(), isNull(), isNull())).thenReturn(page);

        mockMvc.perform(get("/api/tasks").param("page", "1").param("pageSize", "10"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.list[0].id").value(1))
                .andExpect(jsonPath("$.data.total").value(1))
                .andExpect(jsonPath("$.data.page").value(1))
                .andExpect(jsonPath("$.data.pageSize").value(10));
    }

    @Test
    void listInvalidPageReturns40000() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        when(taskService.listTasks(eq(1L), eq(0), eq(10), isNull(), isNull(), isNull()))
                .thenThrow(new BusinessException(ErrorCode.PARAM_ERROR, "页码须从 1 开始"));

        mockMvc.perform(get("/api/tasks").param("page", "0").param("pageSize", "10"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000))
                .andExpect(jsonPath("$.message").value("页码须从 1 开始"));
    }

    @Test
    void getDetailSuccess() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        when(taskService.getTask(1L, 2L)).thenReturn(sampleVo(2L));

        mockMvc.perform(get("/api/tasks/2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(2))
                .andExpect(jsonPath("$.data.status").value("TODO"));
    }

    @Test
    void getDetailNotFoundReturns40400() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        when(taskService.getTask(1L, 99L))
                .thenThrow(new BusinessException(ErrorCode.NOT_FOUND, "任务不存在"));

        mockMvc.perform(get("/api/tasks/99"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(40400))
                .andExpect(jsonPath("$.message").value("任务不存在"))
                .andExpect(jsonPath("$.data").value(nullValue()));
    }

    @Test
    void createSuccess() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        when(taskService.createTask(eq(1L), any(TaskRequest.class))).thenReturn(3L);

        // WebMvcTest 中 Jackson 对 LocalDateTime 默认接受 ISO-8601；与线上 application.yml 的 date-format 无关
        String body = """
                {
                  "title": "新任务",
                  "description": "desc",
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-03-30T18:00:00"
                }
                """;

        mockMvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("创建成功"))
                .andExpect(jsonPath("$.data.id").value(3));
    }

    @Test
    void createValidationFails() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        String body = """
                {
                  "title": "",
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-03-30T18:00:00"
                }
                """;

        mockMvc.perform(post("/api/tasks").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000))
                .andExpect(jsonPath("$.message").value("参数校验失败"))
                .andExpect(jsonPath("$.data.title").exists());
    }

    @Test
    void updateSuccess() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        String body = """
                {
                  "title": "改标题",
                  "description": null,
                  "status": "IN_PROGRESS",
                  "priority": "HIGH",
                  "dueAt": "2026-03-30T20:00:00"
                }
                """;

        mockMvc.perform(put("/api/tasks/5").contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("更新成功"));

        verify(taskService).updateTask(eq(1L), eq(5L), any(TaskRequest.class));
    }

    @Test
    void deleteSuccess() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);

        mockMvc.perform(delete("/api/tasks/7"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("删除成功"));

        verify(taskService).deleteTask(1L, 7L);
    }

    @Test
    void invalidJsonReturns40000() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(1L);
        mockMvc.perform(post("/api/tasks")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(40000))
                .andExpect(jsonPath("$.message").value("参数格式不正确"));
    }

    private static TaskVO sampleVo(long id) {
        Task t = new Task();
        t.setId(id);
        t.setUserId(1L);
        t.setTitle("t");
        t.setDescription("d");
        t.setStatus(Task.Status.TODO);
        t.setPriority(Task.Priority.MEDIUM);
        t.setDueAt(LocalDateTime.of(2026, 3, 30, 18, 0));
        t.setCreatedAt(LocalDateTime.of(2026, 3, 20, 10, 0));
        t.setUpdatedAt(LocalDateTime.of(2026, 3, 20, 11, 0));
        return TaskVO.fromEntity(t);
    }
}
