package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.entity.PersonalTaskLog;
import com.example.lab1.entity.Task;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskLogRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Pageable;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
class TaskOperationLogServiceImplTest {

    @Mock
    private PersonalTaskLogRepository personalTaskLogRepository;

    @Mock
    private TeamTaskLogRepository teamTaskLogRepository;

    @Mock
    private TaskRepository taskRepository;

    @Mock
    private TeamTaskRepository teamTaskRepository;

    @Mock
    private UserRepository userRepository;

    @Mock
    private TeamPermissionService teamPermissionService;

    @InjectMocks
    private TaskOperationLogServiceImpl logService;

    @Test
    @DisplayName("recordPersonalTaskAction 正常写入并填充所有字段")
    void recordPersonalTaskAction_savesCorrectLog() {
        long ownerUserId = 100L;
        long actorId = 200L;
        long taskId = 300L;
        String taskTitle = "测试任务";
        String summary = "创建了任务";
        String detailJson = "{\"priority\":\"HIGH\"}";

        User actor = new User();
        actor.setId(actorId);
        actor.setUsername("test_actor");
        when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));

        logService.recordPersonalTaskAction(
                ownerUserId, actorId, taskId,
                TaskLogAction.TASK_CREATED,
                TaskLogTargetType.PERSONAL_TASK,
                taskTitle, summary, detailJson);

        ArgumentCaptor<PersonalTaskLog> captor = ArgumentCaptor.forClass(PersonalTaskLog.class);
        verify(personalTaskLogRepository).save(captor.capture());
        PersonalTaskLog saved = captor.getValue();

        assertEquals(taskId, saved.getTaskId());
        assertEquals(ownerUserId, saved.getOwnerUserId());
        assertEquals(actorId, saved.getActorId());
        assertEquals("test_actor", saved.getActorNameSnapshot());
        assertEquals(TaskLogAction.TASK_CREATED, saved.getAction());
        assertEquals(TaskLogTargetType.PERSONAL_TASK, saved.getTargetType());
        assertEquals(summary.trim(), saved.getSummary());
        assertEquals(detailJson, saved.getDetailJson());
        assertEquals(taskTitle, saved.getTaskTitleSnapshot());
        // createdAt 由 JPA @CreationTimestamp 在真实持久化时生成，Mock 环境下为 null，不在此处断言
    }

    @Test
    @DisplayName("recordPersonalTaskAction 当用户不存在时，actorNameSnapshot 为 Unknown")
    void recordPersonalTaskAction_unknownActor() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        logService.recordPersonalTaskAction(
                1L, 999L, 10L,
                TaskLogAction.TASK_CREATED,
                TaskLogTargetType.PERSONAL_TASK,
                "title", "summary", null);

        ArgumentCaptor<PersonalTaskLog> captor = ArgumentCaptor.forClass(PersonalTaskLog.class);
        verify(personalTaskLogRepository).save(captor.capture());
        assertEquals("Unknown", captor.getValue().getActorNameSnapshot());
    }

    @Test
    @DisplayName("listPersonalTaskLogs 权限通过，返回转换后的日志列表")
    void listPersonalTaskLogs_ownerCanRead() {
        long userId = 100L;
        long taskId = 300L;
        int limit = 5;

        Task task = new Task();
        task.setId(taskId);
        task.setUserId(userId);
        when(taskRepository.findByIdAndUserId(taskId, userId)).thenReturn(Optional.of(task));

        PersonalTaskLog log1 = createLog(1L, taskId, userId, "test", TaskLogAction.TASK_CREATED,
                "创建了任务", LocalDateTime.of(2026, 6, 1, 10, 0));
        PersonalTaskLog log2 = createLog(2L, taskId, userId, "test", TaskLogAction.TASK_STATUS_CHANGED,
                "状态变更", LocalDateTime.of(2026, 6, 1, 11, 0));

        when(personalTaskLogRepository.findByTaskIdAndOwnerUserIdOrderByCreatedAtDescIdDesc(
                eq(taskId), eq(userId), any(Pageable.class)))
                .thenReturn(List.of(log2, log1));

        List<TaskLogVO> result = logService.listPersonalTaskLogs(userId, taskId, limit);

        assertEquals(2, result.size());
        assertEquals(2L, result.get(0).getId());
        assertEquals(TaskLogAction.TASK_STATUS_CHANGED, result.get(0).getAction());
        assertEquals("状态变更", result.get(0).getSummary());
        assertEquals(1L, result.get(1).getId());
        assertEquals(TaskLogAction.TASK_CREATED, result.get(1).getAction());
    }

    @Test
    @DisplayName("listPersonalTaskLogs 任务不属于用户，抛出 NOT_FOUND 异常")
    void listPersonalTaskLogs_notOwner_throwsNotFound() {
        long userId = 100L;
        long taskId = 300L;

        when(taskRepository.findByIdAndUserId(taskId, userId)).thenReturn(Optional.empty());

        BusinessException ex = assertThrows(BusinessException.class,
                () -> logService.listPersonalTaskLogs(userId, taskId, 20));
        assertEquals(ErrorCode.NOT_FOUND, ex.getCode());
        assertEquals("任务不存在", ex.getMessage());
    }

    @Test
    @DisplayName("listPersonalTaskLogs 无日志时返回空列表")
    void listPersonalTaskLogs_emptyList() {
        long userId = 100L;
        long taskId = 300L;

        Task task = new Task();
        task.setId(taskId);
        task.setUserId(userId);
        when(taskRepository.findByIdAndUserId(taskId, userId)).thenReturn(Optional.of(task));

        when(personalTaskLogRepository.findByTaskIdAndOwnerUserIdOrderByCreatedAtDescIdDesc(
                eq(taskId), eq(userId), any(Pageable.class)))
                .thenReturn(List.of());

        List<TaskLogVO> result = logService.listPersonalTaskLogs(userId, taskId, 20);
        assertEquals(0, result.size());
    }

    private PersonalTaskLog createLog(long id, long taskId, long ownerUserId, String actorName,
                                      TaskLogAction action, String summary, LocalDateTime createdAt) {
        PersonalTaskLog log = new PersonalTaskLog();
        log.setId(id);
        log.setTaskId(taskId);
        log.setOwnerUserId(ownerUserId);
        log.setActorId(200L);
        log.setActorNameSnapshot(actorName);
        log.setAction(action);
        log.setTargetType(TaskLogTargetType.PERSONAL_TASK);
        log.setSummary(summary);
        log.setDetailJson(null);
        log.setTaskTitleSnapshot("title");
        log.setCreatedAt(createdAt);
        return log;
    }
}