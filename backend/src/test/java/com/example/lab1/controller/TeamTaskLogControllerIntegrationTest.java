package com.example.lab1.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.User;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;
import com.example.lab1.service.impl.TeamTaskServiceImpl;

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
 * {@link TeamTaskLogController} + {@link TaskOperationLogServiceImpl} 垂直切片：
 * H2 落库、真实权限校验、standalone MockMvc 调用 GET 接口。
 */
@DataJpaTest
@Import({
    TaskOperationLogServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("TeamTaskLogController 集成测试（H2 + MockMvc）")
class TeamTaskLogControllerIntegrationTest {

    @Autowired private TaskOperationLogServiceImpl taskOperationLogService;
    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private MockMvc mockMvc;
    private long teamId;
    private long adminUserId;
    private long memberUserId;
    private long outsiderUserId;

    @BeforeEach
    void seedAndMvc() {
        teamTaskLogRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        adminUserId = userRepository.save(user("team_admin")).getId();
        memberUserId = userRepository.save(user("team_member")).getId();
        outsiderUserId = userRepository.save(user("outsider")).getId();

        Team team = new Team();
        team.setName("log-api-team");
        teamId = teamRepository.save(team).getId();

        saveMember(adminUserId, TeamRole.ADMIN);
        saveMember(memberUserId, TeamRole.MEMBER);

        TeamTaskLogController controller =
                new TeamTaskLogController(taskOperationLogService, currentUserIdProvider);
        mockMvc =
                MockMvcBuilders.standaloneSetup(controller)
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
    }

    @Nested
    @DisplayName("功能正确性")
    class FunctionalCorrectness {

        @Test
        void member_listsCreationAndStatusLogsViaHttp() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);

            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("HTTP 日志任务"));

            TeamTask task = teamTaskRepository.findById(taskId).orElseThrow();
            task.setAssigneeId(adminUserId);
            teamTaskRepository.save(task);

            UpdateTeamTaskStatusRequest statusReq = new UpdateTeamTaskStatusRequest();
            statusReq.setStatus(TeamTask.Status.IN_PROGRESS);
            teamTaskService.patchStatus(adminUserId, teamId, taskId, statusReq);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data", hasSize(2)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_STATUS_CHANGED"))
                    .andExpect(jsonPath("$.data[0].teamId").value(teamId))
                    .andExpect(jsonPath("$.data[0].taskId").value(taskId))
                    .andExpect(jsonPath("$.data[0].actorName").value("team_admin"))
                    .andExpect(jsonPath("$.data[1].action").value("TASK_CREATED"));
        }

        @Test
        void member_listsEmptyWhenTaskHasNoLogs() throws Exception {
            TeamTask task = teamTaskRepository.save(directTask("无日志任务"));
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(
                            get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, task.getId()))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.code").value(0))
                    .andExpect(jsonPath("$.data", hasSize(0)));
        }

        @Test
        void admin_canQueryLogsViaHttp() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("管理员查询"));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(1)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_CREATED"));
        }

        @Test
        void logsIsolatedByTaskId() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskOne = teamTaskService.createTask(adminUserId, teamId, sampleRequest("任务甲"));
            long taskTwo = teamTaskService.createTask(adminUserId, teamId, sampleRequest("任务乙"));
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskOne))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(1)))
                    .andExpect(jsonPath("$.data[0].taskTitleSnapshot").value("任务甲"));

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskTwo))
                    .andExpect(jsonPath("$.data", hasSize(1)))
                    .andExpect(jsonPath("$.data[0].taskTitleSnapshot").value("任务乙"));
        }
    }

    @Nested
    @DisplayName("Lab4-final — HTTP 读日志")
    class FinalLogTypesViaHttp {

        @Test
        void member_readsUpdatedAssigneeAndDeletedLogsViaHttp() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("Final HTTP"));

            TeamTaskRequest basic = sampleRequest("Final HTTP-改");
            basic.setDescription("desc");
            basic.setPriority(TeamTask.Priority.HIGH);
            teamTaskService.updateTask(adminUserId, teamId, taskId, basic);

            TeamTaskRequest assignee = sampleRequest("Final HTTP-改", memberUserId);
            assignee.setDescription("desc");
            assignee.setPriority(TeamTask.Priority.HIGH);
            teamTaskService.updateTask(adminUserId, teamId, taskId, assignee);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(3)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_ASSIGNEE_CHANGED"))
                    .andExpect(jsonPath("$.data[1].action").value("TASK_UPDATED"))
                    .andExpect(jsonPath("$.data[2].action").value("TASK_CREATED"));
        }

        @Test
        void member_cannotReadLogsAfterTaskDeleted() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("删后查"));

            teamTaskService.deleteTask(adminUserId, teamId, taskId);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND));
        }
    }

    @Nested
    @DisplayName("边界与权限")
    class BoundaryAndPermissions {

        @Test
        void outsider_getsForbidden() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("权限任务"));

            when(currentUserIdProvider.currentUserId()).thenReturn(outsiderUserId);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value(ErrorCode.NOT_TEAM_MEMBER))
                    .andExpect(jsonPath("$.message").value("您不是该团队成员"));
        }

        @Test
        void nonExistentTask_getsNotFound() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, 999_999L))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND));
        }

        @Test
        void nonExistentTeam_getsNotFound() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(get("/api/teams/{teamId}/tasks/{taskId}/logs", 999_999L, 1L))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_NOT_FOUND));
        }

        @Test
        void customLimit_passedThroughHttp() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("limit 测试"));
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(
                            get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId)
                                    .param("limit", "1"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(1)))
                    .andExpect(jsonPath("$.data[0].action").value("TASK_CREATED"));
        }

        @Test
        void taskInOtherTeam_returnsNotFound() throws Exception {
            Team otherTeam = new Team();
            otherTeam.setName("other-team");
            long otherTeamId = teamRepository.save(otherTeam).getId();
            TeamTask otherTask = new TeamTask();
            otherTask.setTeamId(otherTeamId);
            otherTask.setCreatorId(adminUserId);
            otherTask.setTitle("他团队任务");
            otherTask.setStatus(TeamTask.Status.TODO);
            otherTask.setPriority(TeamTask.Priority.MEDIUM);
            otherTask.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
            long otherTaskId = teamTaskRepository.save(otherTask).getId();

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(
                            get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, otherTaskId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value(ErrorCode.TEAM_TASK_NOT_FOUND));
        }

        @Test
        void limitParam_capsReturnedLogCount() throws Exception {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("多条日志"));

            taskOperationLogService.recordTeamTaskAction(
                    teamId,
                    adminUserId,
                    taskId,
                    TaskLogAction.TASK_STATUS_CHANGED,
                    TaskLogTargetType.TEAM_TASK,
                    "多条日志",
                    "第二条",
                    null);
            taskOperationLogService.recordTeamTaskAction(
                    teamId,
                    adminUserId,
                    taskId,
                    TaskLogAction.TASK_STATUS_CHANGED,
                    TaskLogTargetType.TEAM_TASK,
                    "多条日志",
                    "第三条",
                    null);

            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(
                            get("/api/teams/{teamId}/tasks/{taskId}/logs", teamId, taskId)
                                    .param("limit", "2"))
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data", hasSize(2)));
        }
    }

    @Nested
    @DisplayName("红灯测试")
    class RedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：跨团队 taskId 不得返回任何日志内容")
        void queryWithMismatchedTeamAndTask_shouldNeverReturnData() throws Exception {
            Team otherTeam = new Team();
            otherTeam.setName("red-team");
            long otherTeamId = teamRepository.save(otherTeam).getId();
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskId = teamTaskService.createTask(adminUserId, teamId, sampleRequest("红灯隔离"));

            saveMemberOnTeam(otherTeamId, memberUserId, TeamRole.MEMBER);
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);

            mockMvc.perform(
                            get("/api/teams/{teamId}/tasks/{taskId}/logs", otherTeamId, taskId))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.data").value(org.hamcrest.Matchers.nullValue()));
        }
    }

    private void saveMemberOnTeam(long targetTeamId, long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(targetTeamId);
        member.setUserId(userId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    private void saveMember(long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    private static User user(String username) {
        User user = new User();
        user.setUsername(username);
        user.setPasswordHash("hash");
        return user;
    }

    private TeamTask directTask(String title) {
        TeamTask task = new TeamTask();
        task.setTeamId(teamId);
        task.setCreatorId(adminUserId);
        task.setTitle(title);
        task.setStatus(TeamTask.Status.TODO);
        task.setPriority(TeamTask.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }

    private static TeamTaskRequest sampleRequest(String title) {
        return sampleRequest(title, null);
    }

    private static TeamTaskRequest sampleRequest(String title, Long assigneeId) {
        TeamTaskRequest req = new TeamTaskRequest();
        req.setTitle(title);
        req.setAssigneeId(assigneeId);
        req.setStatus(TeamTask.Status.TODO);
        req.setPriority(TeamTask.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }
}
