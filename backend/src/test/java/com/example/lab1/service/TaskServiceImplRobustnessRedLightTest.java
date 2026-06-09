package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.TaskServiceImpl;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.Optional;

/**
 * {@link TaskServiceImpl} Lab3 依赖接入的鲁棒性 / 红灯测试。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("TaskServiceImpl 鲁棒性 / 红灯测试")
class TaskServiceImplRobustnessRedLightTest {

    private static final long USER_ID = 3L;
    private static final long TASK_ID = 88L;

    @Mock private TaskRepository taskRepository;
    @Mock private PersonalTaskDependencyService personalTaskDependencyService;
    @Mock private TaskOperationLogService taskOperationLogService;
    @Mock private CurrentUserIdProvider currentUserIdProvider;
    @InjectMocks private TaskServiceImpl taskService;

    @Test
    void deleteTask_notFound_doesNotTouchDependencies() {
        when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.empty());

        assertThrows(
                BusinessException.class, () -> taskService.deleteTask(USER_ID, TASK_ID));

        verify(personalTaskDependencyService, never()).removeAllRelations(anyLong());
        verify(taskRepository, never()).delete(any(Task.class));
    }

    @Test
    @Disabled("红灯：createTask 直接设为 DONE 时尚未校验前置任务完成，与 updateTask 行为不一致")
    void createTask_toDone_shouldRequirePredecessorsDone() {
        when(taskRepository.save(any(Task.class)))
                .thenAnswer(
                        inv -> {
                            Task t = inv.getArgument(0);
                            t.setId(TASK_ID);
                            return t;
                        });

        TaskRequest req = new TaskRequest();
        req.setTitle("新建即完成");
        req.setStatus(Task.Status.DONE);
        req.setPriority(Task.Priority.LOW);
        req.setDueAt(LocalDateTime.of(2026, 7, 1, 0, 0));

        taskService.createTask(USER_ID, req);

        verify(personalTaskDependencyService).requireAllPredecessorsDone(TASK_ID);
    }

    @Test
    @Disabled("红灯：updateTask 仅在 request.status=DONE 时校验，从 DONE 改回 TODO 不回收校验（产品未要求）")
    void updateTask_fromDoneToTodo_allowedWithoutExtraCheck() {
        Task task = new Task();
        task.setId(TASK_ID);
        task.setUserId(USER_ID);
        task.setTitle("t");
        task.setStatus(Task.Status.DONE);
        task.setPriority(Task.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.now());
        when(taskRepository.findByIdAndUserId(TASK_ID, USER_ID)).thenReturn(Optional.of(task));

        TaskRequest req = new TaskRequest();
        req.setTitle("回退");
        req.setStatus(Task.Status.TODO);
        req.setPriority(Task.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.now());

        taskService.updateTask(USER_ID, TASK_ID, req);

        verify(personalTaskDependencyService, never()).requireAllPredecessorsDone(anyLong());
        assertEquals(Task.Status.TODO, task.getStatus());
    }
}
