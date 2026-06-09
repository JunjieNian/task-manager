package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.PageResult;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.dto.TaskVO;
import com.example.lab1.entity.Task;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.TaskServiceImpl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * {@link TaskServiceImpl} 分页校验与仓储交互（Mock，不连库）。
 * <p>
 * 关键字检索（顺序子序列 LIKE）与列表排序规则见 {@link com.example.lab1.repository.TaskSpecificationsTest} 与
 * {@link com.example.lab1.repository.TaskSpecificationsIntegrationTest}。
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceImplTest {

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private PersonalTaskDependencyService personalTaskDependencyService;

    @Mock
    private TaskOperationLogService taskOperationLogService;

    @Mock
    private CurrentUserIdProvider currentUserIdProvider;

    @InjectMocks
    private TaskServiceImpl taskService;

    @Test
    void listTasks_rejectsPageZero() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> taskService.listTasks(1L, 0, 10, null, null, null));
        assertEquals(ErrorCode.PARAM_ERROR, ex.getCode());
    }

    @Test
    void listTasks_rejectsPageSizeTooLarge() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> taskService.listTasks(1L, 1, 51, null, null, null));
        assertEquals(ErrorCode.PARAM_ERROR, ex.getCode());
    }

    @Test
    void listTasks_usesZeroBasedPageRequest() {
        Task entity = new Task();
        entity.setId(1L);
        entity.setUserId(1L);
        entity.setTitle("x");
        entity.setStatus(Task.Status.TODO);
        entity.setPriority(Task.Priority.LOW);
        entity.setDueAt(LocalDateTime.now());
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        when(taskRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(
                        inv -> {
                            Pageable p = inv.getArgument(1);
                            assertEquals(0, p.getPageNumber());
                            assertEquals(10, p.getPageSize());
                            return new PageImpl<>(List.of(entity), p, 1);
                        });

        PageResult<TaskVO> result = taskService.listTasks(1L, 1, 10, null, null, null);
        assertEquals(1, result.getList().size());
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getPage());
        assertEquals(10, result.getPageSize());
    }

    @Test
    void getTask_notFound_throws40400() {
        when(taskRepository.findByIdAndUserId(9L, 1L)).thenReturn(Optional.empty());
        BusinessException ex =
                assertThrows(BusinessException.class, () -> taskService.getTask(1L, 9L));
        assertEquals(ErrorCode.NOT_FOUND, ex.getCode());
        assertEquals("任务不存在", ex.getMessage());
    }

    @Test
    void createTask_setsUserIdAndSaves() {
        when(currentUserIdProvider.currentUserId()).thenReturn(42L);
        when(taskRepository.save(any(Task.class)))
                .thenAnswer(
                        inv -> {
                            Task t = inv.getArgument(0);
                            t.setId(100L);
                            return t;
                        });

        TaskRequest req = new TaskRequest();
        req.setTitle("  hello  ");
        req.setDescription("d");
        req.setStatus(Task.Status.DONE);
        req.setPriority(Task.Priority.HIGH);
        req.setDueAt(LocalDateTime.of(2026, 4, 1, 12, 0));

        long id = taskService.createTask(42L, req);
        assertEquals(100L, id);

        ArgumentCaptor<Task> cap = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(cap.capture());
        Task saved = cap.getValue();
        assertEquals(42L, saved.getUserId());
        assertEquals("hello", saved.getTitle());
        assertEquals(Task.Status.DONE, saved.getStatus());
    }

    @Test
    @DisplayName("Lab4 质量补充：创建个人任务时记录创建日志")
    void createTask_recordsCreationLog() {
        long userId = 42L;
        long taskId = 100L;
        when(currentUserIdProvider.currentUserId()).thenReturn(userId);
        when(taskRepository.save(any(Task.class)))
                .thenAnswer(
                        inv -> {
                            Task t = inv.getArgument(0);
                            t.setId(taskId);
                            return t;
                        });

        TaskRequest req = new TaskRequest();
        req.setTitle("  quality create  ");
        req.setDescription("d");
        req.setStatus(Task.Status.TODO);
        req.setPriority(Task.Priority.HIGH);
        req.setDueAt(LocalDateTime.of(2026, 6, 10, 12, 0));

        taskService.createTask(userId, req);

        verify(taskOperationLogService)
                .recordPersonalTaskAction(
                        eq(userId),
                        eq(userId),
                        eq(taskId),
                        eq(TaskLogAction.TASK_CREATED),
                        eq(TaskLogTargetType.PERSONAL_TASK),
                        eq("quality create"),
                        eq("创建了任务"),
                        isNull());
    }

    @Nested
    @DisplayName("updateTask — DONE 前置校验")
    class UpdateTaskDoneCheck {

        private static final long USER_ID = 7L;
        private static final long TASK_ID = 50L;

        @Test
        void statusDone_callsRequireAllPredecessorsDone() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            taskService.updateTask(USER_ID, TASK_ID, requestWithStatus(Task.Status.DONE));

            verify(personalTaskDependencyService).requireAllPredecessorsDone(TASK_ID);
            assertEquals(Task.Status.DONE, task.getStatus());
        }

        @Test
        void statusNotDone_skipsPredecessorCheck() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

            taskService.updateTask(USER_ID, TASK_ID, requestWithStatus(Task.Status.IN_PROGRESS));

            verify(personalTaskDependencyService, never()).requireAllPredecessorsDone(anyLong());
            assertEquals(Task.Status.IN_PROGRESS, task.getStatus());
        }

        @Test
        @DisplayName("Lab4 质量补充：状态变化时记录个人任务状态日志")
        void statusChanged_recordsOperationLog() {
            long actorId = 88L;
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));
            when(currentUserIdProvider.currentUserId()).thenReturn(actorId);

            taskService.updateTask(USER_ID, TASK_ID, requestWithStatus(Task.Status.IN_PROGRESS));

            verify(taskOperationLogService)
                    .recordPersonalTaskAction(
                            eq(USER_ID),
                            eq(actorId),
                            eq(TASK_ID),
                            eq(TaskLogAction.TASK_STATUS_CHANGED),
                            eq(TaskLogTargetType.PERSONAL_TASK),
                            eq("更新"),
                            eq("将任务状态从 TODO 改为 IN_PROGRESS"),
                            eq("{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}"));
        }

        @Test
        void blockedByDependency_doesNotApplyDone() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));
            doThrow(new BusinessException(ErrorCode.BLOCKED_BY_DEPENDENCY, "还有 1 个前置任务未完成"))
                    .when(personalTaskDependencyService)
                    .requireAllPredecessorsDone(TASK_ID);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () ->
                                    taskService.updateTask(
                                            USER_ID, TASK_ID, requestWithStatus(Task.Status.DONE)));
            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, ex.getCode());
            assertEquals(Task.Status.TODO, task.getStatus());
        }
    }

    @Nested
    @DisplayName("deleteTask — 先 removeAllRelations 再 delete")
    class DeleteTaskDependencyCleanup {

        private static final long USER_ID = 7L;
        private static final long TASK_ID = 60L;

        @Test
        void removesRelationsBeforeDelete() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));
            when(personalTaskDependencyService.removeAllRelations(TASK_ID))
                    .thenReturn(new DependencyImpactVO(1, 2));

            taskService.deleteTask(USER_ID, TASK_ID);

            InOrder order = inOrder(personalTaskDependencyService, taskRepository);
            order.verify(personalTaskDependencyService).removeAllRelations(TASK_ID);
            order.verify(taskRepository).delete(task);
        }

        @Test
        void notFound_neverCallsRemoveAllRelations() {
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(
                    BusinessException.class, () -> taskService.deleteTask(USER_ID, TASK_ID));

            verify(personalTaskDependencyService, never()).removeAllRelations(anyLong());
            verify(taskRepository, never()).delete(any(Task.class));
        }
    }

    private static Task ownedTask(long taskId, long userId, Task.Status status) {
        Task task = new Task();
        task.setId(taskId);
        task.setUserId(userId);
        task.setTitle("t");
        task.setStatus(status);
        task.setPriority(Task.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));
        return task;
    }

    private static TaskRequest requestWithStatus(Task.Status status) {
        TaskRequest req = new TaskRequest();
        req.setTitle("更新");
        req.setStatus(status);
        req.setPriority(Task.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));
        return req;
    }
}
