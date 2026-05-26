package com.example.lab1.controller;

import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

/**
 * Controller + Service + JPA 切片集成：H2 落库，经 standalone MockMvc 调用真实 Controller。
 */
@DataJpaTest
@Import(PersonalTaskDependencyServiceImpl.class)
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("PersonalTaskDependencyController 集成测试（H2 + MockMvc）")
class PersonalTaskDependencyControllerIntegrationTest {

    private static final long USER_ID = 5L;

    @Autowired private PersonalTaskDependencyServiceImpl service;
    @Autowired private TaskRepository taskRepository;
    @Autowired private PersonalTaskDependencyRepository dependencyRepository;

    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private MockMvc mockMvc;
    private long taskA;
    private long taskB;

    @BeforeEach
    void seedAndMvc() {
        dependencyRepository.deleteAll();
        taskRepository.deleteAll();
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        PersonalTaskDependencyController controller =
                new PersonalTaskDependencyController(service, currentUserIdProvider);
        mockMvc =
                MockMvcBuilders.standaloneSetup(controller)
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();

        taskA = taskRepository.save(newTask("Ctrl-A")).getId();
        taskB = taskRepository.save(newTask("Ctrl-B")).getId();
    }

    @Test
    void postThenGetThenDelete_fullFlow() throws Exception {
        mockMvc.perform(
                        post("/api/tasks/{taskId}/dependencies", taskA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(taskB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNumber());

        mockMvc.perform(get("/api/tasks/{taskId}/dependencies", taskA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1))
                .andExpect(jsonPath("$.data[0].dependsOnTitle").value("Ctrl-B"));

        mockMvc.perform(
                        delete(
                                "/api/tasks/{taskId}/dependencies/{dependsOnTaskId}",
                                taskA,
                                taskB))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("依赖删除成功"));

        mockMvc.perform(get("/api/tasks/{taskId}/dependencies", taskA))
                .andExpect(jsonPath("$.data.length()").value(0));
    }

    @Test
    void postCycle_returnsDependencyCycle() throws Exception {
        mockMvc.perform(
                        post("/api/tasks/{taskId}/dependencies", taskB)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(taskA)))
                .andExpect(status().isOk());

        mockMvc.perform(
                        post("/api/tasks/{taskId}/dependencies", taskA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(taskB)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_CYCLE));
    }

    private static Task newTask(String title) {
        Task task = new Task();
        task.setUserId(USER_ID);
        task.setTitle(title);
        task.setStatus(Task.Status.TODO);
        task.setPriority(Task.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }
}
