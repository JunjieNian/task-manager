package com.example.lab1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;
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

import static org.mockito.Mockito.when;

import java.time.LocalDateTime;

/**
 * {@link TaskServiceImpl} 与真实 {@link PersonalTaskDependencyServiceImpl} 的集成测试（H2）。
 */
@DataJpaTest
@Import({TaskServiceImpl.class, PersonalTaskDependencyServiceImpl.class})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("TaskServiceImpl 集成测试（H2 + 依赖 Service）")
class TaskServiceImplIntegrationTest {

    private static final long USER_ID = 11L;

    @Autowired private TaskServiceImpl taskService;
    @Autowired private PersonalTaskDependencyServiceImpl dependencyService;
    @Autowired private TaskRepository taskRepository;
    @Autowired private PersonalTaskDependencyRepository dependencyRepository;

    @MockBean private TaskOperationLogService taskOperationLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private long taskA;
    private long taskB;

    @BeforeEach
    void seed() {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        dependencyRepository.deleteAll();
        taskRepository.deleteAll();
        taskA = taskRepository.save(newTask("集成-A", Task.Status.TODO)).getId();
        taskB = taskRepository.save(newTask("集成-B", Task.Status.TODO)).getId();
    }

    @Nested
    @DisplayName("updateTask — DONE 前置校验")
    class UpdateTaskDoneCheck {

        @Test
        void blocksDoneUntilPredecessorComplete() {
            dependencyService.addDependency(USER_ID, taskA, taskB);

            BusinessException blocked =
                    assertThrows(
                            BusinessException.class,
                            () -> taskService.updateTask(USER_ID, taskA, doneRequest()));
            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, blocked.getCode());

            Task predecessor = taskRepository.findById(taskB).orElseThrow();
            predecessor.setStatus(Task.Status.DONE);
            taskRepository.save(predecessor);

            taskService.updateTask(USER_ID, taskA, doneRequest());

            assertEquals(Task.Status.DONE, taskRepository.findById(taskA).orElseThrow().getStatus());
        }

        @Test
        void nonDoneUpdate_doesNotRequirePredecessorsDone() {
            dependencyService.addDependency(USER_ID, taskA, taskB);

            TaskRequest req = inProgressRequest();
            taskService.updateTask(USER_ID, taskA, req);

            assertEquals(
                    Task.Status.IN_PROGRESS,
                    taskRepository.findById(taskA).orElseThrow().getStatus());
        }
    }

    @Nested
    @DisplayName("deleteTask — 先清依赖再删任务")
    class DeleteTaskDependencyCleanup {

        @Test
        void clearsEdgesThenRemovesTask() {
            long taskC = taskRepository.save(newTask("集成-C", Task.Status.TODO)).getId();
            dependencyService.addDependency(USER_ID, taskA, taskB);
            dependencyService.addDependency(USER_ID, taskC, taskA);

            taskService.deleteTask(USER_ID, taskA);

            assertThat(taskRepository.findById(taskA)).isEmpty();
            assertThat(dependencyRepository.findByTaskId(taskA)).isEmpty();
            assertThat(dependencyRepository.findByDependsOnTaskId(taskA)).isEmpty();
            assertThat(dependencyRepository.findByTaskIdAndDependsOnTaskId(taskC, taskA))
                    .isEmpty();
        }
    }

    private static Task newTask(String title, Task.Status status) {
        Task task = new Task();
        task.setUserId(USER_ID);
        task.setTitle(title);
        task.setStatus(status);
        task.setPriority(Task.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }

    private static TaskRequest doneRequest() {
        TaskRequest req = new TaskRequest();
        req.setTitle("完成");
        req.setStatus(Task.Status.DONE);
        req.setPriority(Task.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }

    private static TaskRequest inProgressRequest() {
        TaskRequest req = new TaskRequest();
        req.setTitle("进行中");
        req.setStatus(Task.Status.IN_PROGRESS);
        req.setPriority(Task.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }
}
