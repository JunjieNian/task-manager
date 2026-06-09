package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.entity.PersonalTaskLog;
import com.example.lab1.entity.Task;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.TeamTaskLog;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskLogRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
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

    @Nested
    @DisplayName("团队任务日志 — recordTeamTaskAction")
    class RecordTeamTaskAction {

        @Test
        @DisplayName("正常写入并填充所有字段")
        void savesCorrectLog() {
            long teamId = 10L;
            long actorId = 20L;
            long taskId = 30L;
            String taskTitle = "团队任务";
            String summary = "创建了任务";

            User actor = new User();
            actor.setId(actorId);
            actor.setUsername("team_actor");
            when(userRepository.findById(actorId)).thenReturn(Optional.of(actor));

            logService.recordTeamTaskAction(
                    teamId,
                    actorId,
                    taskId,
                    TaskLogAction.TASK_CREATED,
                    TaskLogTargetType.TEAM_TASK,
                    taskTitle,
                    summary,
                    null);

            ArgumentCaptor<TeamTaskLog> captor = ArgumentCaptor.forClass(TeamTaskLog.class);
            verify(teamTaskLogRepository).save(captor.capture());
            TeamTaskLog saved = captor.getValue();

            assertEquals(teamId, saved.getTeamId());
            assertEquals(taskId, saved.getTaskId());
            assertEquals(actorId, saved.getActorId());
            assertEquals("team_actor", saved.getActorNameSnapshot());
            assertEquals(TaskLogAction.TASK_CREATED, saved.getAction());
            assertEquals(TaskLogTargetType.TEAM_TASK, saved.getTargetType());
            assertEquals(summary, saved.getSummary());
            assertEquals(taskTitle, saved.getTaskTitleSnapshot());
        }

        @Test
        @DisplayName("操作人不存在时 actorNameSnapshot 为 Unknown")
        void unknownActor() {
            when(userRepository.findById(888L)).thenReturn(Optional.empty());

            logService.recordTeamTaskAction(
                    1L,
                    888L,
                    2L,
                    TaskLogAction.TASK_CREATED,
                    TaskLogTargetType.TEAM_TASK,
                    "title",
                    "summary",
                    null);

            ArgumentCaptor<TeamTaskLog> captor = ArgumentCaptor.forClass(TeamTaskLog.class);
            verify(teamTaskLogRepository).save(captor.capture());
            assertEquals("Unknown", captor.getValue().getActorNameSnapshot());
        }

        @Test
        @DisplayName("状态变更日志正常写入")
        void statusChanged_savesCorrectLog() {
            User actor = new User();
            actor.setId(20L);
            actor.setUsername("assignee");
            when(userRepository.findById(20L)).thenReturn(Optional.of(actor));

            logService.recordTeamTaskAction(
                    10L,
                    20L,
                    30L,
                    TaskLogAction.TASK_STATUS_CHANGED,
                    TaskLogTargetType.TEAM_TASK,
                    "团队任务",
                    "将任务状态从 TODO 改为 DONE",
                    "{\"oldStatus\":\"TODO\",\"newStatus\":\"DONE\"}");

            ArgumentCaptor<TeamTaskLog> captor = ArgumentCaptor.forClass(TeamTaskLog.class);
            verify(teamTaskLogRepository).save(captor.capture());
            TeamTaskLog saved = captor.getValue();

            assertEquals(TaskLogAction.TASK_STATUS_CHANGED, saved.getAction());
            assertEquals("将任务状态从 TODO 改为 DONE", saved.getSummary());
            assertEquals("{\"oldStatus\":\"TODO\",\"newStatus\":\"DONE\"}", saved.getDetailJson());
            assertEquals("assignee", saved.getActorNameSnapshot());
        }

        @Test
        @DisplayName("summary 为空时抛出 IllegalArgumentException")
        void blankSummary_throws() {
            assertThrows(
                    IllegalArgumentException.class,
                    () ->
                            logService.recordTeamTaskAction(
                                    1L,
                                    2L,
                                    3L,
                                    TaskLogAction.TASK_CREATED,
                                    TaskLogTargetType.TEAM_TASK,
                                    "title",
                                    "   ",
                                    null));
        }
    }

    @Nested
    @DisplayName("团队任务日志 — listTeamTaskLogs")
    class ListTeamTaskLogs {

        private static final long USER_ID = 100L;
        private static final long TEAM_ID = 10L;
        private static final long TASK_ID = 300L;

        @Test
        @DisplayName("团队成员可读，返回倒序 VO 列表")
        void memberCanRead() {
            TeamMember membership = new TeamMember();
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(membership);

            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

            TeamTaskLog newer = createTeamLog(2L, "状态变更", TaskLogAction.TASK_STATUS_CHANGED,
                    LocalDateTime.of(2026, 6, 2, 11, 0));
            TeamTaskLog older = createTeamLog(1L, "创建了任务", TaskLogAction.TASK_CREATED,
                    LocalDateTime.of(2026, 6, 2, 10, 0));

            when(teamTaskLogRepository.findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            eq(TEAM_ID), eq(TASK_ID), any(Pageable.class)))
                    .thenReturn(List.of(newer, older));

            List<TaskLogVO> result = logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 20);

            assertEquals(2, result.size());
            assertEquals(2L, result.get(0).getId());
            assertEquals(TaskLogAction.TASK_STATUS_CHANGED, result.get(0).getAction());
            assertEquals(TEAM_ID, result.get(0).getTeamId());
            assertEquals(1L, result.get(1).getId());
        }

        @Test
        @DisplayName("非团队成员抛出 NOT_TEAM_MEMBER")
        void notMember_throwsForbidden() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID))
                    .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 20));

            assertEquals(ErrorCode.NOT_TEAM_MEMBER, ex.getCode());
        }

        @Test
        @DisplayName("任务不存在抛出 TEAM_TASK_NOT_FOUND")
        void taskNotFound_throws() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 20));

            assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        }

        @Test
        @DisplayName("无日志时返回空列表")
        void emptyList() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskLogRepository.findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            eq(TEAM_ID), eq(TASK_ID), any(Pageable.class)))
                    .thenReturn(List.of());

            assertThat(logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 20)).isEmpty();
        }

        @Test
        @DisplayName("limit<=0 时使用默认 20")
        void limitZero_usesDefaultPageSize() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskLogRepository.findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            eq(TEAM_ID), eq(TASK_ID), any(Pageable.class)))
                    .thenReturn(List.of());

            logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 0);

            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(teamTaskLogRepository)
                    .findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            eq(TEAM_ID), eq(TASK_ID), pageableCaptor.capture());
            assertEquals(20, pageableCaptor.getValue().getPageSize());
        }

        @Test
        @DisplayName("limit>100 时封顶为 100")
        void limitOverMax_capsAt100() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));
            when(teamTaskLogRepository.findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            eq(TEAM_ID), eq(TASK_ID), any(Pageable.class)))
                    .thenReturn(List.of());

            logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 500);

            ArgumentCaptor<Pageable> pageableCaptor = ArgumentCaptor.forClass(Pageable.class);
            verify(teamTaskLogRepository)
                    .findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            eq(TEAM_ID), eq(TASK_ID), pageableCaptor.capture());
            assertEquals(100, pageableCaptor.getValue().getPageSize());
        }

        @Test
        @DisplayName("完整映射 TaskLogVO 各字段")
        void mapsAllFieldsToVo() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            TeamTask task = new TeamTask();
            task.setId(TASK_ID);
            task.setTeamId(TEAM_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

            TeamTaskLog entity = createTeamLog(9L, "创建了任务", TaskLogAction.TASK_CREATED,
                    LocalDateTime.of(2026, 6, 8, 15, 30));
            entity.setDetailJson("{\"key\":\"value\"}");
            entity.setTaskTitleSnapshot("快照标题");
            when(teamTaskLogRepository.findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            eq(TEAM_ID), eq(TASK_ID), any(Pageable.class)))
                    .thenReturn(List.of(entity));

            TaskLogVO vo = logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 20).get(0);

            assertEquals(9L, vo.getId());
            assertEquals(TASK_ID, vo.getTaskId());
            assertEquals(TEAM_ID, vo.getTeamId());
            assertEquals(200L, vo.getActorId());
            assertEquals("team_actor", vo.getActorName());
            assertEquals(TaskLogAction.TASK_CREATED, vo.getAction());
            assertEquals(TaskLogTargetType.TEAM_TASK, vo.getTargetType());
            assertEquals("创建了任务", vo.getSummary());
            assertEquals("{\"key\":\"value\"}", vo.getDetailJson());
            assertEquals("快照标题", vo.getTaskTitleSnapshot());
            assertEquals(LocalDateTime.of(2026, 6, 8, 15, 30), vo.getCreatedAt());
        }

        @Test
        @DisplayName("任务不属于该团队时抛出 TEAM_TASK_NOT_FOUND")
        void taskWrongTeam_throwsNotFound() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
            when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 20));

            assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
            verify(teamTaskLogRepository, never())
                    .findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            anyLong(), anyLong(), any(Pageable.class));
        }

        @Test
        @DisplayName("非成员时不查询任务与日志表")
        void notMember_doesNotQueryRepositories() {
            when(teamPermissionService.requireMembership(TEAM_ID, USER_ID))
                    .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

            assertThrows(
                    BusinessException.class,
                    () -> logService.listTeamTaskLogs(USER_ID, TEAM_ID, TASK_ID, 20));

            verify(teamTaskRepository, never()).findByIdAndTeamId(anyLong(), anyLong());
            verify(teamTaskLogRepository, never())
                    .findByTeamIdAndTaskIdOrderByCreatedAtDescIdDesc(
                            anyLong(), anyLong(), any(Pageable.class));
        }
    }

    private TeamTaskLog createTeamLog(
            long id, String summary, TaskLogAction action, LocalDateTime createdAt) {
        TeamTaskLog log = new TeamTaskLog();
        log.setId(id);
        log.setTeamId(10L);
        log.setTaskId(300L);
        log.setActorId(200L);
        log.setActorNameSnapshot("team_actor");
        log.setAction(action);
        log.setTargetType(TaskLogTargetType.TEAM_TASK);
        log.setSummary(summary);
        log.setTaskTitleSnapshot("团队任务");
        log.setCreatedAt(createdAt);
        return log;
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