package com.example.lab1.smoke;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.controller.PersonalTaskDependencyController;
import com.example.lab1.controller.TeamTaskDependencyController;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.Task;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TaskOperationLogService;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;
import com.example.lab1.service.impl.TaskServiceImpl;
import com.example.lab1.service.impl.TeamTaskServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDateTime;

/**
 * {@code feature/backend-task-dependency} 分支全局冒烟：个人 + 团队依赖 API、Task 服务 DONE/删除接入，H2 单场景串联。
 * <p>
 * 运行：{@code mvn -Dtest=BackendTaskDependencyGlobalSmokeTest test}
 */
@Tag("smoke")
@DataJpaTest
@Import({
    PersonalTaskDependencyServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskServiceImpl.class,
    TeamTaskServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("backend-task-dependency 全局冒烟")
class BackendTaskDependencyGlobalSmokeTest {

    private static final long PERSONAL_USER = 11L;
    private static final long ADMIN_ID = 1L;
    private static final long MEMBER_ID = 2L;

    private long teamId;

    @Autowired private PersonalTaskDependencyServiceImpl personalDependencyService;
    @Autowired private TeamTaskDependencyServiceImpl teamDependencyService;
    @Autowired private TaskServiceImpl taskService;
    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TaskRepository taskRepository;
    @Autowired private PersonalTaskDependencyRepository personalDependencyRepository;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskDependencyRepository teamDependencyRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;

    @MockBean private CurrentUserIdProvider currentUserIdProvider;
    @MockBean private ActivityLogService activityLogService;
    @MockBean private TaskOperationLogService taskOperationLogService;

    private MockMvc personalDependencyMvc;
    private MockMvc teamDependencyMvc;

    private long personalA;
    private long personalB;
    private long teamA;
    private long teamB;

    @BeforeEach
    void resetDatabaseAndMvc() {
        personalDependencyRepository.deleteAll();
        teamDependencyRepository.deleteAll();
        taskRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();

        Team team = new Team();
        team.setName("test-team");
        teamId = teamRepository.save(team).getId();

        personalDependencyMvc =
                MockMvcBuilders.standaloneSetup(
                                new PersonalTaskDependencyController(
                                        personalDependencyService, currentUserIdProvider))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();
        teamDependencyMvc =
                MockMvcBuilders.standaloneSetup(
                                new TeamTaskDependencyController(
                                        teamDependencyService, currentUserIdProvider))
                        .setControllerAdvice(new GlobalExceptionHandler())
                        .build();

        saveMember(ADMIN_ID, TeamRole.ADMIN);
        saveMember(MEMBER_ID, TeamRole.MEMBER);

        personalA = taskRepository.save(personalTask("冒烟-个人-A")).getId();
        personalB = taskRepository.save(personalTask("冒烟-个人-B")).getId();
        teamA = teamTaskRepository.save(teamTask("冒烟-团队-A", MEMBER_ID)).getId();
        teamB = teamTaskRepository.save(teamTask("冒烟-团队-B", null)).getId();
    }

    @Test
    @DisplayName("个人 + 团队依赖纵向切片一次跑通")
    void smoke_personalAndTeamVerticalSlice() throws Exception {
        runPersonalSmoke();
        runTeamSmoke();
    }

    private void runPersonalSmoke() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(PERSONAL_USER);

        personalDependencyMvc
                .perform(
                        post("/api/tasks/{taskId}/dependencies", personalA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(personalB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0));

        personalDependencyMvc
                .perform(get("/api/tasks/{taskId}/dependencies", personalA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        personalDependencyMvc
                .perform(
                        post("/api/tasks/{taskId}/dependencies", personalB)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(personalA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_CYCLE));

        try {
            taskService.updateTask(PERSONAL_USER, personalA, donePersonalRequest());
        } catch (BusinessException ex) {
            assertThat(ex.getCode()).isEqualTo(ErrorCode.BLOCKED_BY_DEPENDENCY);
        }

        Task pred = taskRepository.findById(personalB).orElseThrow();
        pred.setStatus(Task.Status.DONE);
        taskRepository.save(pred);
        taskService.updateTask(PERSONAL_USER, personalA, donePersonalRequest());
        assertThat(taskRepository.findById(personalA).orElseThrow().getStatus())
                .isEqualTo(Task.Status.DONE);

        personalDependencyMvc
                .perform(
                        post("/api/tasks/{taskId}/dependencies", personalB)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(personalA)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value(ErrorCode.DEPENDENCY_CYCLE));

        taskService.deleteTask(PERSONAL_USER, personalA);
        assertThat(taskRepository.findById(personalA)).isEmpty();
        assertThat(personalDependencyRepository.findByTaskId(personalA)).isEmpty();
    }

    private void runTeamSmoke() throws Exception {
        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);

        teamDependencyMvc
                .perform(
                        post(
                                        "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                        teamId,
                                        teamA)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("{\"dependsOnTaskId\": %d}".formatted(teamB)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").isNumber());

        when(currentUserIdProvider.currentUserId()).thenReturn(MEMBER_ID);
        teamDependencyMvc
                .perform(
                        get(
                                "/api/teams/{teamId}/tasks/{taskId}/dependencies",
                                teamId,
                                teamA))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(1));

        UpdateTeamTaskStatusRequest patchDone = new UpdateTeamTaskStatusRequest();
        patchDone.setStatus(TeamTask.Status.DONE);
        try {
            teamTaskService.patchStatus(MEMBER_ID, teamId, teamA, patchDone);
        } catch (BusinessException ex) {
            assertThat(ex.getCode()).isEqualTo(ErrorCode.BLOCKED_BY_DEPENDENCY);
        }

        TeamTask pred = teamTaskRepository.findById(teamB).orElseThrow();
        pred.setStatus(TeamTask.Status.DONE);
        teamTaskRepository.save(pred);
        teamTaskService.patchStatus(MEMBER_ID, teamId, teamA, patchDone);

        when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
        long teamC = teamTaskRepository.save(teamTask("冒烟-团队-C", null)).getId();
        teamDependencyService.addDependency(ADMIN_ID, teamId, teamC, teamA);

        teamTaskService.deleteTask(ADMIN_ID, teamId, teamA);

        assertThat(teamTaskRepository.findById(teamA)).isEmpty();
        assertThat(teamDependencyRepository.findByTeamIdAndTaskId(teamId, teamA)).isEmpty();
        verify(activityLogService)
                .record(
                        eq(teamId),
                        eq(ADMIN_ID),
                        eq("TASK_DELETED"),
                        eq("TEAM_TASK"),
                        eq(teamA),
                        eq(
                                "{\"removedAsSuccessor\":1,\"removedAsPredecessor\":1,\"totalRemoved\":2}"));
    }

    private void saveMember(long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    private Task personalTask(String title) {
        Task task = new Task();
        task.setUserId(PERSONAL_USER);
        task.setTitle(title);
        task.setStatus(Task.Status.TODO);
        task.setPriority(Task.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }

    private TeamTask teamTask(String title, Long assigneeId) {
        TeamTask task = new TeamTask();
        task.setTeamId(teamId);
        task.setCreatorId(ADMIN_ID);
        task.setAssigneeId(assigneeId);
        task.setTitle(title);
        task.setStatus(TeamTask.Status.TODO);
        task.setPriority(TeamTask.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }

    private static TaskRequest donePersonalRequest() {
        TaskRequest req = new TaskRequest();
        req.setTitle("完成");
        req.setStatus(Task.Status.DONE);
        req.setPriority(Task.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }
}
