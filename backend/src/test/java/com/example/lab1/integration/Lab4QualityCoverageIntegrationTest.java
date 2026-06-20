package com.example.lab1.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.controller.PersonalTaskLogController;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.entity.Task;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.PersonalTaskLogRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamPermissionService;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;
import com.example.lab1.service.impl.TaskServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

/**
 * 成员 E 的 Lab4 质量收口补充：接口、越权与旧功能回归的最小可执行门禁。
 */
@DataJpaTest
@Import({
    TaskServiceImpl.class,
    PersonalTaskDependencyServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4 成员 E 质量覆盖 — 个人日志与回归门禁")
class Lab4QualityCoverageIntegrationTest {

    @Autowired private TaskServiceImpl taskService;
    @Autowired private PersonalTaskDependencyServiceImpl dependencyService;
    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;
    @Autowired private TaskRepository taskRepository;
    @Autowired private PersonalTaskDependencyRepository dependencyRepository;
    @Autowired private PersonalTaskLogRepository personalTaskLogRepository;
    @Autowired private UserRepository userRepository;

    @MockBean private CurrentUserIdProvider currentUserIdProvider;
    @MockBean private TeamPermissionService teamPermissionService;

    private MockMvc logMvc;
    private long ownerUserId;
    private long outsiderUserId;

    @BeforeEach
    void seed() {
        personalTaskLogRepository.deleteAll();
        dependencyRepository.deleteAll();
        taskRepository.deleteAll();
        userRepository.deleteAll();

        ownerUserId = userRepository.save(user("quality_owner")).getId();
        outsiderUserId = userRepository.save(user("quality_outsider")).getId();

        when(currentUserIdProvider.currentUserId()).thenReturn(ownerUserId);
        logMvc =
                MockMvcBuilders.standaloneSetup(
                                new PersonalTaskLogController(
                                        taskOperationLogService, currentUserIdProvider))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
    }

    @Nested
    @DisplayName("日志接口与权限")
    class LogApiAndPermission {

        @Test
        @DisplayName("TC-09: 创建个人任务后日志接口返回 TASK_CREATED")
        void tc09_createPersonalTaskThenQueryCreationLog() throws Exception {
            long taskId = taskService.createTask(ownerUserId, request("TC-09 个人日志", Task.Status.TODO));

            logMvc.perform(get("/api/tasks/{taskId}/logs", taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data", hasSize(1)))
                    .andExpect(jsonPath("$.data[0].taskId").value(taskId))
                    .andExpect(jsonPath("$.data[0].actorName").value("quality_owner"))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_CREATED"))
                    .andExpect(jsonPath("$.data[0].targetType").value("PERSONAL_TASK"))
                    .andExpect(jsonPath("$.data[0].summary").value("创建了任务"))
                    .andExpect(jsonPath("$.data[0].taskTitleSnapshot").value("TC-09 个人日志"));
        }

        @Test
        @DisplayName("TC-13: 非拥有者查询个人任务日志返回 404 且不泄露数据")
        void tc13_outsiderCannotQueryPersonalTaskLogs() throws Exception {
            long taskId = taskService.createTask(ownerUserId, request("TC-13 私有任务", Task.Status.TODO));

            when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

            logMvc.perform(get("/api/tasks/{taskId}/logs", taskId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_FOUND))
                    .andExpect(jsonPath("$.message").value("任务不存在"))
                    .andExpect(jsonPath("$.data").value(nullValue()));
        }
    }

    @Test
    @DisplayName("Lab1~Lab3 回归：个人任务 CRUD 与依赖 DONE 门禁不被日志接入破坏")
    void lab1ToLab3Regression_personalCrudAndDependencyGate() {
        long successorId = taskService.createTask(ownerUserId, request("后继任务", Task.Status.TODO));
        long predecessorId = taskService.createTask(ownerUserId, request("前置任务", Task.Status.TODO));
        dependencyService.addDependency(ownerUserId, successorId, predecessorId);

        BusinessException blocked =
                assertThrows(
                        BusinessException.class,
                        () -> taskService.updateTask(
                                ownerUserId, successorId, request("后继任务", Task.Status.DONE)));
        assertThat(blocked.getCode()).isEqualTo(ErrorCode.BLOCKED_BY_DEPENDENCY);
        assertThat(taskRepository.findById(successorId).orElseThrow().getStatus())
                .isEqualTo(Task.Status.TODO);

        taskService.updateTask(ownerUserId, predecessorId, request("前置完成", Task.Status.DONE));
        taskService.updateTask(ownerUserId, successorId, request("后继完成", Task.Status.DONE));

        assertThat(taskRepository.findById(predecessorId).orElseThrow().getStatus())
                .isEqualTo(Task.Status.DONE);
        // 两次 updateTask 同时改了状态与标题（"前置任务"→"前置完成"、"后继任务"→"后继完成"），
        // 因此每次各写 1 条 TASK_STATUS_CHANGED + 1 条 TASK_UPDATED（成员 B final 基本信息日志）。
        // 合计：2×TASK_CREATED + 2×TASK_STATUS_CHANGED + 2×TASK_UPDATED = 6。
        assertThat(personalTaskLogRepository.count()).isEqualTo(6);

        taskService.deleteTask(ownerUserId, predecessorId);

        assertThat(taskRepository.findById(predecessorId)).isEmpty();
        assertThat(dependencyRepository.findByDependsOnTaskId(predecessorId)).isEmpty();
        // 删除前置任务后，后继任务日志仍可查询，倒序为 UPDATED → STATUS_CHANGED → CREATED。
        assertThat(taskOperationLogService.listPersonalTaskLogs(ownerUserId, successorId, 20))
                .extracting(log -> log.getAction().name())
                .containsExactly("TASK_UPDATED", "TASK_STATUS_CHANGED", "TASK_CREATED");
    }

    private static TaskRequest request(String title, Task.Status status) {
        TaskRequest req = new TaskRequest();
        req.setTitle(title);
        req.setDescription("quality coverage");
        req.setStatus(status);
        req.setPriority(Task.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }

    private static User user(String username) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash("hash");
        return user;
    }
}
