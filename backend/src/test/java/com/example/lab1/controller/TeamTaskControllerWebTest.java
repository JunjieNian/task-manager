package com.example.lab1.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.hamcrest.Matchers.nullValue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doNothing;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamTaskService;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@link TeamTaskController} Web 层契约与全局异常处理（不连真实数据库）。
 *
 * <p>阶段 F2（progress.md）：MockMvc 覆盖团队任务 GET 列表/详情、POST 创建、PUT 更新、PATCH 状态、DELETE 删除及
 * 权限/校验/404 等失败路径，满足课程「至少一个 Controller 层测试」要求。
 *
 * <p>类级 {@code @Tag("F2")}；部分用例显式断言「每请求一次」解析当前用户并委托给 {@link TeamTaskService}。
 */
@Tag("F2")
@WebMvcTest(controllers = TeamTaskController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class TeamTaskControllerWebTest {

    private static final long USER_ID = 1L;
    private static final long TEAM_ID = 100L;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TeamTaskService teamTaskService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    @Test
    void listReturnsTeamTaskVos() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        TeamTaskVO vo = sampleVo(1L, "团队任务一");
        when(teamTaskService.listTasks(USER_ID, TEAM_ID)).thenReturn(List.of(vo));

        mockMvc.perform(get("/api/teams/{teamId}/tasks", TEAM_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("success"))
                .andExpect(jsonPath("$.data[0].id").value(1))
                .andExpect(jsonPath("$.data[0].teamId").value(TEAM_ID))
                .andExpect(jsonPath("$.data[0].title").value("团队任务一"))
                .andExpect(jsonPath("$.data[0].status").value("TODO"));

        verify(teamTaskService).listTasks(USER_ID, TEAM_ID);
    }

    /** E2：列表 JSON 包含 creatorName / assigneeName（由 Service 填充）。 */
    @Test
    void listReturnsCreatorAndAssigneeNamesInPayload() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        TeamTaskVO vo = sampleVo(1L, "展示名任务");
        vo.setCreatorName("alice");
        vo.setAssigneeName("bob");
        when(teamTaskService.listTasks(USER_ID, TEAM_ID)).thenReturn(List.of(vo));

        mockMvc.perform(get("/api/teams/{teamId}/tasks", TEAM_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].creatorName").value("alice"))
                .andExpect(jsonPath("$.data[0].assigneeName").value("bob"));
    }

    @Test
    void listEmpty_returnsEmptyArray() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.listTasks(USER_ID, TEAM_ID)).thenReturn(List.of());

        mockMvc.perform(get("/api/teams/{teamId}/tasks", TEAM_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data").isArray())
                .andExpect(jsonPath("$.data", hasSize(0)));
    }

    @Test
    void listNotTeamMember_returns60301() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.listTasks(USER_ID, TEAM_ID))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        mockMvc.perform(get("/api/teams/{teamId}/tasks", TEAM_ID))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.message").value("您不是该团队成员"));
    }

    @Test
    void getByIdReturnsTeamTaskVo() throws Exception {
        long taskId = 50L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        TeamTaskVO vo = sampleVo(taskId, "详情任务");
        when(teamTaskService.getTask(USER_ID, TEAM_ID, taskId)).thenReturn(vo);

        mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.id").value(taskId))
                .andExpect(jsonPath("$.data.title").value("详情任务"));

        verify(teamTaskService).getTask(USER_ID, TEAM_ID, taskId);
    }

    /** E2：详情 JSON 含展示名字段；未指派时 assigneeName 可为 null。 */
    @Test
    void getByIdReturnsDisplayNames() throws Exception {
        long taskId = 50L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        TeamTaskVO vo = sampleVo(taskId, "详情任务");
        vo.setCreatorName("carol");
        vo.setAssigneeName(null);
        when(teamTaskService.getTask(USER_ID, TEAM_ID, taskId)).thenReturn(vo);

        mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.creatorName").value("carol"))
                .andExpect(jsonPath("$.data.assigneeName").value(nullValue()));
    }

    @Test
    void getByIdNotFound_returns60402() throws Exception {
        long taskId = 99L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.getTask(USER_ID, TEAM_ID, taskId))
                .thenThrow(new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));

        mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                .andExpect(jsonPath("$.message").value("团队任务不存在"));
    }

    @Test
    void getByIdNotTeamMember_returns60301() throws Exception {
        long taskId = 50L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.getTask(USER_ID, TEAM_ID, taskId))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.message").value("您不是该团队成员"));
    }

    @Test
    void createReturnsNewId() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.createTask(eq(USER_ID), eq(TEAM_ID), any(TeamTaskRequest.class)))
                .thenReturn(3L);

        String body =
                """
                {
                  "title": "新团队任务",
                  "description": null,
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-06-01T12:00:00",
                  "assigneeId": null
                }
                """;

        mockMvc.perform(
                        post("/api/teams/{teamId}/tasks", TEAM_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("创建成功"))
                .andExpect(jsonPath("$.data.id").value(3));

        verify(teamTaskService).createTask(eq(USER_ID), eq(TEAM_ID), any(TeamTaskRequest.class));
    }

    @Test
    void createNotAdmin_returns60302() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.createTask(eq(USER_ID), eq(TEAM_ID), any(TeamTaskRequest.class)))
                .thenThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限"));

        String body =
                """
                {
                  "title": "x",
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-06-01T12:00:00"
                }
                """;

        mockMvc.perform(
                        post("/api/teams/{teamId}/tasks", TEAM_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN));
    }

    @Test
    void createAssigneeNotTeamMember_returns60403() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.createTask(eq(USER_ID), eq(TEAM_ID), any(TeamTaskRequest.class)))
                .thenThrow(
                        new BusinessException(
                                ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, "指派对象不是该团队成员"));

        String body =
                """
                {
                  "title": "x",
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-06-01T12:00:00",
                  "assigneeId": 99
                }
                """;

        mockMvc.perform(
                        post("/api/teams/{teamId}/tasks", TEAM_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.message").value("指派对象不是该团队成员"));
    }

    @Test
    void createValidationError_returns40000WithDetails() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        String body =
                """
                {
                  "title": "",
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-06-01T12:00:00"
                }
                """;

        mockMvc.perform(
                        post("/api/teams/{teamId}/tasks", TEAM_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数校验失败"))
                .andExpect(jsonPath("$.data.title").isNotEmpty());
    }

    /** 与 POST 一致：{@link com.example.lab1.dto.TeamTaskRequest} 对 title 的 @NotBlank / @Size 约束。 */
    @Test
    void createTitleTooLong_returns40000() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        String longTitle = "x".repeat(101);

        String body =
                """
                {
                  "title": "%s",
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-06-01T12:00:00"
                }
                """
                        .formatted(longTitle);

        mockMvc.perform(
                        post("/api/teams/{teamId}/tasks", TEAM_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数校验失败"))
                .andExpect(jsonPath("$.data.title").isNotEmpty());
    }

    @Test
    void createUnreadableJson_returns40000() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        String body =
                """
                {
                  "title": "x",
                  "status": "NOT_A_STATUS",
                  "priority": "MEDIUM",
                  "dueAt": "2026-06-01T12:00:00"
                }
                """;

        mockMvc.perform(
                        post("/api/teams/{teamId}/tasks", TEAM_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数格式不正确"));
    }

    @Test
    void updateSuccess() throws Exception {
        long taskId = 7L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        String body =
                """
                {
                  "title": "改标题",
                  "description": "d",
                  "status": "IN_PROGRESS",
                  "priority": "HIGH",
                  "dueAt": "2026-07-01T10:00:00",
                  "assigneeId": null
                }
                """;

        mockMvc.perform(
                        put("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("更新成功"));

        verify(teamTaskService).updateTask(eq(USER_ID), eq(TEAM_ID), eq(taskId), any(TeamTaskRequest.class));
    }

    @Test
    void updateValidationError_titleBlank_returns40000() throws Exception {
        long taskId = 7L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        String body =
                """
                {
                  "title": "",
                  "description": "d",
                  "status": "IN_PROGRESS",
                  "priority": "HIGH",
                  "dueAt": "2026-07-01T10:00:00",
                  "assigneeId": null
                }
                """;

        mockMvc.perform(
                        put("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数校验失败"))
                .andExpect(jsonPath("$.data.title").isNotEmpty());
    }

    @Test
    void updateUnreadableJson_invalidEnum_returns40000() throws Exception {
        long taskId = 7L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        String body =
                """
                {
                  "title": "改标题",
                  "description": "d",
                  "status": "NOT_A_STATUS",
                  "priority": "HIGH",
                  "dueAt": "2026-07-01T10:00:00",
                  "assigneeId": null
                }
                """;

        mockMvc.perform(
                        put("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数格式不正确"));
    }

    @Test
    void updateNotAdmin_returns60302() throws Exception {
        long taskId = 7L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限"))
                .when(teamTaskService)
                .updateTask(eq(USER_ID), eq(TEAM_ID), eq(taskId), any(TeamTaskRequest.class));

        String body =
                """
                {
                  "title": "改标题",
                  "description": "d",
                  "status": "IN_PROGRESS",
                  "priority": "HIGH",
                  "dueAt": "2026-07-01T10:00:00",
                  "assigneeId": null
                }
                """;

        mockMvc.perform(
                        put("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN));
    }

    @Test
    void updateNotFound_returns60402() throws Exception {
        long taskId = 404L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doThrow(new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"))
                .when(teamTaskService)
                .updateTask(eq(USER_ID), eq(TEAM_ID), eq(taskId), any(TeamTaskRequest.class));

        String body =
                """
                {
                  "title": "改标题",
                  "description": "d",
                  "status": "IN_PROGRESS",
                  "priority": "HIGH",
                  "dueAt": "2026-07-01T10:00:00",
                  "assigneeId": null
                }
                """;

        mockMvc.perform(
                        put("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                .andExpect(jsonPath("$.message").value("团队任务不存在"));
    }

    @Test
    void updateAssigneeNotTeamMember_returns60403() throws Exception {
        long taskId = 405L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doThrow(new BusinessException(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, "指派对象不是该团队成员"))
                .when(teamTaskService)
                .updateTask(eq(USER_ID), eq(TEAM_ID), eq(taskId), any(TeamTaskRequest.class));

        String body =
                """
                {
                  "title": "改标题",
                  "description": "d",
                  "status": "IN_PROGRESS",
                  "priority": "HIGH",
                  "dueAt": "2026-07-01T10:00:00",
                  "assigneeId": 99
                }
                """;

        mockMvc.perform(
                        put("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER));
    }

    @Test
    void patchStatusSuccess_returnsStatusUpdatedMessage() throws Exception {
        long taskId = 60L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doNothing()
                .when(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));

        String body = """
                {"status":"IN_PROGRESS"}
                """;

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("状态更新成功"));

        verify(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));
    }

    @Test
    void patchStatusNotTeamMember_returns60301() throws Exception {
        long taskId = 60L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"))
                .when(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));

        String body = """
                {"status":"DONE"}
                """;

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                .andExpect(jsonPath("$.message").value("您不是该团队成员"));
    }

    @Test
    void patchStatusNotAssignee_returns60304() throws Exception {
        long taskId = 60L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doThrow(new BusinessException(ErrorCode.NOT_TASK_ASSIGNEE, "只能更新分配给自己的任务状态"))
                .when(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));

        String body = """
                {"status":"DONE"}
                """;

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TASK_ASSIGNEE))
                .andExpect(jsonPath("$.message").value("只能更新分配给自己的任务状态"));
    }

    @Test
    void patchStatusTaskNotFound_returns60402() throws Exception {
        long taskId = 404L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doThrow(new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"))
                .when(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));

        String body = """
                {"status":"TODO"}
                """;

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                .andExpect(jsonPath("$.message").value("团队任务不存在"));
    }

    @Test
    void patchStatusMissingStatus_returns40000() throws Exception {
        long taskId = 60L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        String body = """
                {}
                """;

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数校验失败"))
                .andExpect(jsonPath("$.data.status").isNotEmpty());
    }

    @Test
    void patchStatusInvalidStatusEnum_returns40000() throws Exception {
        long taskId = 60L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        String body =
                """
                {"status":"NOT_A_VALID_STATUS"}
                """;

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数格式不正确"));
    }

    @Test
    void patchStatusInvalidJson_returns40000() throws Exception {
        long taskId = 60L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{not json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.PARAM_ERROR))
                .andExpect(jsonPath("$.message").value("参数格式不正确"));
    }

    @Test
    void patchStatus_unknownJsonPropertiesIgnored_stillSucceeds() throws Exception {
        long taskId = 60L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doNothing()
                .when(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));

        String body =
                """
                {"status":"TODO","unexpectedField":true,"title":"不应被接受"}
                """;

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("状态更新成功"));

        verify(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));
    }

    @Test
    void deleteSuccess() throws Exception {
        long taskId = 8L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        mockMvc.perform(delete("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.message").value("删除成功"));

        verify(teamTaskService).deleteTask(USER_ID, TEAM_ID, taskId);
    }

    @Test
    void deleteNotAdmin_returns60302() throws Exception {
        long taskId = 8L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要团队管理员或负责人权限"))
                .when(teamTaskService)
                .deleteTask(USER_ID, TEAM_ID, taskId);

        mockMvc.perform(delete("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value(ErrorCode.REQUIRE_ADMIN));
    }

    @Test
    void deleteNotFound_returns60402() throws Exception {
        long taskId = 404L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doThrow(new BusinessException(ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"))
                .when(teamTaskService)
                .deleteTask(USER_ID, TEAM_ID, taskId);

        mockMvc.perform(delete("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND))
                .andExpect(jsonPath("$.message").value("团队任务不存在"));
    }

    @Test
    void list_resolvesCurrentUserOnceAndDelegatesToService() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.listTasks(USER_ID, TEAM_ID)).thenReturn(List.of());

        mockMvc.perform(get("/api/teams/{teamId}/tasks", TEAM_ID)).andExpect(status().isOk());

        verify(currentUserIdProvider, times(1)).currentUserId();
        verify(teamTaskService).listTasks(USER_ID, TEAM_ID);
    }

    @Test
    void getById_resolvesCurrentUserOnceAndDelegatesToService() throws Exception {
        long taskId = 77L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.getTask(USER_ID, TEAM_ID, taskId)).thenReturn(sampleVo(taskId, "F2"));

        mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId)).andExpect(status().isOk());

        verify(currentUserIdProvider, times(1)).currentUserId();
        verify(teamTaskService).getTask(USER_ID, TEAM_ID, taskId);
    }

    @Test
    void create_resolvesCurrentUserOnceAndDelegatesToService() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        when(teamTaskService.createTask(eq(USER_ID), eq(TEAM_ID), any(TeamTaskRequest.class)))
                .thenReturn(9L);

        String body =
                """
                {
                  "title": "F2 委托",
                  "description": null,
                  "status": "TODO",
                  "priority": "MEDIUM",
                  "dueAt": "2026-06-01T12:00:00",
                  "assigneeId": null
                }
                """;

        mockMvc.perform(
                        post("/api/teams/{teamId}/tasks", TEAM_ID)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk());

        verify(currentUserIdProvider, times(1)).currentUserId();
        verify(teamTaskService).createTask(eq(USER_ID), eq(TEAM_ID), any(TeamTaskRequest.class));
    }

    @Test
    void putUpdate_resolvesCurrentUserOnceAndDelegatesToService() throws Exception {
        long taskId = 12L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        String body =
                """
                {
                  "title": "PUT F2",
                  "description": null,
                  "status": "IN_PROGRESS",
                  "priority": "HIGH",
                  "dueAt": "2026-07-01T10:00:00",
                  "assigneeId": null
                }
                """;

        mockMvc.perform(
                        put("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk());

        verify(currentUserIdProvider, times(1)).currentUserId();
        verify(teamTaskService).updateTask(eq(USER_ID), eq(TEAM_ID), eq(taskId), any(TeamTaskRequest.class));
    }

    @Test
    void patchStatus_resolvesCurrentUserOnceAndDelegatesToService() throws Exception {
        long taskId = 60L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);
        doNothing()
                .when(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));

        String body = """
                {"status":"DONE"}
                """;

        mockMvc.perform(
                        patch("/api/teams/{teamId}/tasks/{taskId}/status", TEAM_ID, taskId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(body))
                .andExpect(status().isOk());

        verify(currentUserIdProvider, times(1)).currentUserId();
        verify(teamTaskService)
                .patchStatus(
                        eq(USER_ID),
                        eq(TEAM_ID),
                        eq(taskId),
                        any(UpdateTeamTaskStatusRequest.class));
    }

    @Test
    void delete_resolvesCurrentUserOnceAndDelegatesToService() throws Exception {
        long taskId = 8L;
        when(currentUserIdProvider.currentUserId()).thenReturn(USER_ID);

        mockMvc.perform(delete("/api/teams/{teamId}/tasks/{taskId}", TEAM_ID, taskId))
                .andExpect(status().isOk());

        verify(currentUserIdProvider, times(1)).currentUserId();
        verify(teamTaskService).deleteTask(USER_ID, TEAM_ID, taskId);
    }

    private static TeamTaskVO sampleVo(long id, String title) {
        return TeamTaskVO.fromEntity(sampleTaskEntity(id, title));
    }

    private static TeamTask sampleTaskEntity(long id, String title) {
        TeamTask t = new TeamTask();
        t.setId(id);
        t.setTeamId(TEAM_ID);
        t.setCreatorId(USER_ID);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(TeamTask.Status.TODO);
        t.setPriority(TeamTask.Priority.MEDIUM);
        t.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0, 0));
        t.setCreatedAt(LocalDateTime.of(2026, 5, 1, 10, 0, 0));
        t.setUpdatedAt(LocalDateTime.of(2026, 5, 2, 10, 0, 0));
        return t;
    }
}
