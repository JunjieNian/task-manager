package com.example.lab1.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.notNullValue;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TaskOperationLogService;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

/**
 * {@link TeamTaskLogController} Web 层测试（Lab4 团队任务操作日志）。
 */
@WebMvcTest(controllers = TeamTaskLogController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
@DisplayName("TeamTaskLogController Web 测试")
class TeamTaskLogControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TaskOperationLogService taskOperationLogService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    private static final long MEMBER_ID = 10L;
    private static final long TEAM_ID = 100L;
    private static final long TASK_ID = 200L;

    @Nested
    @DisplayName("功能正确性")
    class FunctionalCorrectness {

        @Test
        void listTeamLogs_memberSuccess() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);

            TaskLogVO log = createLogVO(1L, "创建了任务", TaskLogAction.TASK_CREATED,
                    LocalDateTime.of(2026, 6, 8, 10, 0));
            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenReturn(List.of(log));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.message").value("success"))
                    .andExpect(jsonPath("$.data", hasSize(1)))
                    .andExpect(jsonPath("$.data[0].id").value(1))
                    .andExpect(jsonPath("$.data[0].teamId").value(TEAM_ID))
                    .andExpect(jsonPath("$.data[0].taskId").value(TASK_ID))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_CREATED"))
                    .andExpect(jsonPath("$.data[0].summary").value("创建了任务"));
        }

        @Test
        void listTeamLogs_memberEmpty() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenReturn(Collections.emptyList());

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data").isArray())
                    .andExpect(jsonPath("$.data", hasSize(0)));
        }

        @Test
        void listTeamLogs_returnsStatusChangeEntry() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);

            TaskLogVO statusLog = createLogVO(
                    2L,
                    "将任务状态从 TODO 改为 IN_PROGRESS",
                    TaskLogAction.TASK_STATUS_CHANGED,
                    LocalDateTime.of(2026, 6, 8, 12, 0));
            statusLog.setDetailJson("{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}");
            TaskLogVO createLog = createLogVO(
                    1L, "创建了任务", TaskLogAction.TASK_CREATED, LocalDateTime.of(2026, 6, 8, 10, 0));

            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenReturn(List.of(statusLog, createLog));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(2)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_STATUS_CHANGED"))
                    .andExpect(jsonPath("$.data[0].summary").value("将任务状态从 TODO 改为 IN_PROGRESS"))
                    .andExpect(jsonPath("$.data[0].detailJson").value(
                            "{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}"))
                    .andExpect(jsonPath("$.data[1].action").value("TASK_CREATED"));
        }

        @Test
        void listTeamLogs_returnsFullTaskLogVoFields() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);

            TaskLogVO log = createLogVO(5L, "创建了任务", TaskLogAction.TASK_CREATED,
                    LocalDateTime.of(2026, 6, 8, 9, 0));
            log.setActorId(99L);
            log.setActorName("creator");
            log.setTargetType(TaskLogTargetType.TEAM_TASK);
            log.setTaskTitleSnapshot("完整字段任务");
            log.setDetailJson("{\"note\":\"x\"}");

            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenReturn(List.of(log));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data[0].id").value(5))
                    .andExpect(jsonPath("$.data[0].actorId").value(99))
                    .andExpect(jsonPath("$.data[0].actorName").value("creator"))
                    .andExpect(jsonPath("$.data[0].targetType").value("TEAM_TASK"))
                    .andExpect(jsonPath("$.data[0].taskTitleSnapshot").value("完整字段任务"))
                    .andExpect(jsonPath("$.data[0].detailJson").value("{\"note\":\"x\"}"))
                    .andExpect(jsonPath("$.data[0].createdAt").value("2026-06-08 09:00:00"));
        }

        @Test
        void listTeamLogs_usesDefaultLimitWhenParamOmitted() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenReturn(Collections.emptyList());

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isOk());

            verify(taskOperationLogService).listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20);
        }
    }

    @Nested
    @DisplayName("Lab4-final — 各 action 序列化")
    class FinalLogActionSerialization {

        @Test
        void listTeamLogs_returnsUpdatedAssigneeDeletedAndDependencyActions() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);

            TaskLogVO updated = createLogVO(5L, "更新了任务标题", TaskLogAction.TASK_UPDATED,
                    LocalDateTime.of(2026, 6, 8, 11, 0));
            updated.setDetailJson("{\"changes\":[{\"field\":\"title\"}]}");

            TaskLogVO assignee = createLogVO(4L, "将任务负责人从 未指派 改为 member_a",
                    TaskLogAction.TASK_ASSIGNEE_CHANGED, LocalDateTime.of(2026, 6, 8, 10, 30));

            TaskLogVO dependencyAdded = createLogVO(3L, "添加了前置任务依赖",
                    TaskLogAction.TASK_DEPENDENCY_ADDED, LocalDateTime.of(2026, 6, 8, 10, 20));
            dependencyAdded.setTargetType(TaskLogTargetType.TASK_DEPENDENCY);

            TaskLogVO unassigned = createLogVO(2L, "因成员离开取消任务指派",
                    TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE, LocalDateTime.of(2026, 6, 8, 10, 10));

            TaskLogVO deleted = createLogVO(1L, "删除了任务", TaskLogAction.TASK_DELETED,
                    LocalDateTime.of(2026, 6, 8, 10, 0));

            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenReturn(List.of(updated, assignee, dependencyAdded, unassigned, deleted));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(5)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_UPDATED"))
                    .andExpect(jsonPath("$.data[1].action").value("TASK_ASSIGNEE_CHANGED"))
                    .andExpect(jsonPath("$.data[2].action").value("TASK_DEPENDENCY_ADDED"))
                    .andExpect(jsonPath("$.data[2].targetType").value("TASK_DEPENDENCY"))
                    .andExpect(jsonPath("$.data[3].action").value("TASK_UNASSIGNED_BY_MEMBER_LEAVE"))
                    .andExpect(jsonPath("$.data[4].action").value("TASK_DELETED"));
        }
    }

    @Nested
    @DisplayName("边界与异常")
    class BoundaryAndErrors {

        @Test
        void listTeamLogs_notMemberReturnsForbidden() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.message").value("您不是该团队成员"))
                    .andExpect(jsonPath("$.data").value(nullValue()));
        }

        @Test
        void listTeamLogs_taskNotFoundReturnsNotFound() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenThrow(new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                    .andExpect(jsonPath("$.message").value("团队任务不存在"));
        }

        @Test
        void listTeamLogs_teamNotFoundReturnsNotFound() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenThrow(new BusinessException(ErrorCode.TEAM_NOT_FOUND, "团队不存在"));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_NOT_FOUND))
                    .andExpect(jsonPath("$.message").value("团队不存在"));
        }

        @Test
        void listTeamLogs_invalidTeamId_nonPositive() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", 0, TASK_ID))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                    .andExpect(jsonPath("$.message").value("参数校验失败"))
                    .andExpect(jsonPath("$.data").value(notNullValue()));
        }

        @Test
        void listTeamLogs_invalidTaskId_negative() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, -1))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR));
        }

        @Test
        void listTeamLogs_customLimit_passesToService() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            int customLimit = 5;
            when(taskOperationLogService.listTeamTaskLogs(
                            eq(MEMBER_ID), eq(TEAM_ID), eq(TASK_ID), eq(customLimit)))
                    .thenReturn(Collections.emptyList());

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID)
                            .param("limit", String.valueOf(customLimit)))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }

        @Test
        void listTeamLogs_negativeLimit_passesToService() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, -3))
                    .thenReturn(Collections.emptyList());

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID)
                            .param("limit", "-3"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0));
        }
    }

    @Nested
    @DisplayName("红灯测试")
    class RedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：非成员不应通过伪造 teamId 读取他团队任务日志")
        void outsiderWithMatchingTaskId_shouldNotLeakLogs() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
            when(taskOperationLogService.listTeamTaskLogs(MEMBER_ID, TEAM_ID, TASK_ID, 20))
                    .thenReturn(List.of(createLogVO(1L, "泄露", TaskLogAction.TASK_CREATED,
                            LocalDateTime.now())));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", TEAM_ID, TASK_ID))
                    .andExpect(status().isForbidden());
        }
    }

    private TaskLogVO createLogVO(long id, String summary, TaskLogAction action, LocalDateTime createdAt) {
        TaskLogVO vo = new TaskLogVO();
        vo.setId(id);
        vo.setTaskId(TASK_ID);
        vo.setTeamId(TEAM_ID);
        vo.setActorId(MEMBER_ID);
        vo.setActorName("team_admin");
        vo.setAction(action);
        vo.setTargetType(TaskLogTargetType.TEAM_TASK);
        vo.setSummary(summary);
        vo.setDetailJson(null);
        vo.setTaskTitleSnapshot("团队任务");
        vo.setCreatedAt(createdAt);
        return vo;
    }
}
