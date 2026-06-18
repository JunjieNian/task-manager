package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.mockito.Mockito.lenient;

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
        long userId = 42L;
        when(currentUserIdProvider.currentUserId()).thenReturn(userId);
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

        long id = taskService.createTask(userId, req);
        assertEquals(100L, id);

        ArgumentCaptor<Task> cap = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(cap.capture());
        Task saved = cap.getValue();
        assertEquals(userId, saved.getUserId());
        assertEquals("hello", saved.getTitle());
        assertEquals(Task.Status.DONE, saved.getStatus());

        verify(taskOperationLogService).recordPersonalTaskAction(
                eq(userId),
                eq(userId),
                eq(100L),
                eq(TaskLogAction.TASK_CREATED),
                eq(TaskLogTargetType.PERSONAL_TASK),
                eq("hello"),
                eq("创建了任务"),
                eq(null)
        );
    }

    // ---------- 原有嵌套：DONE 前置校验 ----------
    @Nested
    @DisplayName("updateTask — DONE 前置校验")
    class UpdateTaskDoneCheck {

        private static final long USER_ID = 7L;
        private static final long TASK_ID = 50L;

        @Test
        void statusDone_callsRequireAllPredecessorsDone() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));

            taskService.updateTask(USER_ID, TASK_ID, requestWithStatus(Task.Status.DONE));

            verify(personalTaskDependencyService).requireAllPredecessorsDone(TASK_ID);
            assertEquals(Task.Status.DONE, task.getStatus());
        }

        @Test
        void statusNotDone_skipsPredecessorCheck() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));

            taskService.updateTask(USER_ID, TASK_ID, requestWithStatus(Task.Status.IN_PROGRESS));

            verify(personalTaskDependencyService, never()).requireAllPredecessorsDone(anyLong());
            assertEquals(Task.Status.IN_PROGRESS, task.getStatus());
        }

        @Test
        void blockedByDependency_doesNotApplyDone() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            // 这个测试里 currentUserIdProvider 可能不会被调用，因为前置检查先抛异常，
            // 但我们仍然 stub 了，用 lenient 避免 UnnecessaryStubbingException。
            lenient().when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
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

    // ---------- 原有嵌套：删除清理依赖 ----------
    @Nested
    @DisplayName("deleteTask — 先 removeAllRelations 再 delete")
    class DeleteTaskDependencyCleanup {

        private static final long USER_ID = 7L;
        private static final long TASK_ID = 60L;

        @Test
        void removesRelationsBeforeDelete() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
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
            // currentUserIdProvider 可能不会被调用，因为查找任务就直接抛异常了
            lenient().when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(
                    BusinessException.class, () -> taskService.deleteTask(USER_ID, TASK_ID));

            verify(personalTaskDependencyService, never()).removeAllRelations(anyLong());
            verify(taskRepository, never()).delete(any(Task.class));
        }
    }

    // ---------- 新增嵌套：更新与删除日志记录 ----------
    @Nested
    @DisplayName("更新与删除操作日志记录")
    class LoggingOnUpdateAndDelete {

        private static final long USER_ID = 10L;
        private static final long TASK_ID = 200L;

        @Test
        @DisplayName("修改状态时记录 TASK_STATUS_CHANGED 日志")
        void updateTask_statusChanged_logsStatusChange() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));

            // 只修改状态，标题保持不变，避免触发 TASK_UPDATED
            TaskRequest req = new TaskRequest();
            req.setTitle(task.getTitle());            // "t"
            req.setStatus(Task.Status.DONE);
            req.setPriority(task.getPriority());      // MEDIUM
            req.setDueAt(task.getDueAt());

            taskService.updateTask(USER_ID, TASK_ID, req);

            // 只应记录状态变更日志
            verify(taskOperationLogService, times(1)).recordPersonalTaskAction(
                    eq(USER_ID),
                    eq(USER_ID),
                    eq(TASK_ID),
                    eq(TaskLogAction.TASK_STATUS_CHANGED),
                    eq(TaskLogTargetType.PERSONAL_TASK),
                    eq("t"),
                    anyString(),
                    anyString()
            );
        }

        @Test
        @DisplayName("修改基本信息时记录 TASK_UPDATED 日志")
        void updateTask_infoChanged_logsUpdate() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));

            TaskRequest req = new TaskRequest();
            req.setTitle("新标题");
            req.setStatus(Task.Status.TODO);         // 状态不变
            req.setPriority(Task.Priority.HIGH);     // 优先级变
            req.setDueAt(task.getDueAt());

            taskService.updateTask(USER_ID, TASK_ID, req);

            verify(taskOperationLogService, times(1)).recordPersonalTaskAction(
                    eq(USER_ID),
                    eq(USER_ID),
                    eq(TASK_ID),
                    eq(TaskLogAction.TASK_UPDATED),
                    eq(TaskLogTargetType.PERSONAL_TASK),
                    eq("新标题"),
                    anyString(),
                    anyString()
            );
        }

        @Test
        @DisplayName("同时修改状态和基本信息时记录两条日志")
        void updateTask_bothChanged_logsBoth() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));

            TaskRequest req = new TaskRequest();
            req.setTitle("新标题");
            req.setStatus(Task.Status.DONE);
            req.setPriority(Task.Priority.HIGH);
            req.setDueAt(task.getDueAt());

            taskService.updateTask(USER_ID, TASK_ID, req);

            ArgumentCaptor<TaskLogAction> actionCaptor = ArgumentCaptor.forClass(TaskLogAction.class);
            verify(taskOperationLogService, times(2)).recordPersonalTaskAction(
                    eq(USER_ID),
                    eq(USER_ID),
                    eq(TASK_ID),
                    actionCaptor.capture(),
                    eq(TaskLogTargetType.PERSONAL_TASK),
                    anyString(),
                    anyString(),
                    anyString()
            );
            List<TaskLogAction> actions = actionCaptor.getAllValues();
            assertEquals(2, actions.size());
            assertEquals(TaskLogAction.TASK_STATUS_CHANGED, actions.get(0));
            assertEquals(TaskLogAction.TASK_UPDATED, actions.get(1));
        }

        @Test
        @DisplayName("无任何变更时不记录日志")
        void updateTask_noChange_noLog() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));

            TaskRequest req = new TaskRequest();
            req.setTitle(task.getTitle());
            req.setStatus(task.getStatus());
            req.setPriority(task.getPriority());
            req.setDueAt(task.getDueAt());

            taskService.updateTask(USER_ID, TASK_ID, req);

            // 由于没有修改，不应调用日志服务
            verify(taskOperationLogService, never()).recordPersonalTaskAction(
                    anyLong(), anyLong(), anyLong(), any(), any(), anyString(), anyString(), anyString());
        }

        @Test
        @DisplayName("删除任务时记录 TASK_DELETED 日志")
        void deleteTask_logsDeletion() {
            Task task = ownedTask(TASK_ID, USER_ID, Task.Status.TODO);
            when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));
            when(personalTaskDependencyService.removeAllRelations(TASK_ID))
                    .thenReturn(new DependencyImpactVO(0, 0));

            taskService.deleteTask(USER_ID, TASK_ID);

            InOrder order = inOrder(taskOperationLogService, personalTaskDependencyService, taskRepository);
            order.verify(taskOperationLogService).recordPersonalTaskAction(
                    eq(USER_ID),
                    eq(USER_ID),
                    eq(TASK_ID),
                    eq(TaskLogAction.TASK_DELETED),
                    eq(TaskLogTargetType.PERSONAL_TASK),
                    eq("t"),
                    eq("删除了任务"),
                    eq(null)
            );
            order.verify(personalTaskDependencyService).removeAllRelations(TASK_ID);
            order.verify(taskRepository).delete(task);
        }

        @Test
        @DisplayName("删除任务时若任务不存在，不记录日志")
        void deleteTask_notFound_noLog() {
            // 查找不到任务就会抛异常，currentUserIdProvider 不会调用
            lenient().when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
            when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.empty());

            assertThrows(BusinessException.class, () -> taskService.deleteTask(USER_ID, TASK_ID));

            verify(taskOperationLogService, never()).recordPersonalTaskAction(
                    anyLong(), anyLong(), anyLong(), any(), any(), anyString(), anyString(), anyString());
        }
    }

    // ---------- 辅助方法 ----------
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