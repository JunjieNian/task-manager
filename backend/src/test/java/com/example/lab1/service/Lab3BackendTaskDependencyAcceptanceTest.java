package com.example.lab1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.entity.Task;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;
import com.example.lab1.service.impl.TaskServiceImpl;
import com.example.lab1.service.impl.TeamTaskServiceImpl;
import com.example.lab1.service.util.DependencyGraphChecker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * Lab3 {@code backend-task-dependency} 分支要点验收（H2）：环检测、DONE 阻塞、跨 scope、删除清理。
 * <p>
 * 对照 {@code docs/lab3_dev_plan.md} §9.1 四条核心规则。
 */
@DataJpaTest
@Import({
    PersonalTaskDependencyServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskServiceImpl.class,
    TeamTaskServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab3 依赖要点验收（集成）")
class Lab3BackendTaskDependencyAcceptanceTest {

    private static final long PERSONAL_USER = 11L;
    private static final long OTHER_USER = 22L;
    private static final long ADMIN_ID = 1L;

    private long teamId;
    private long otherTeamId;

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

    @MockBean private ActivityLogService activityLogService;
    @MockBean private TaskOperationLogService taskOperationLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private long personalA;
    private long personalB;
    private long teamTaskA;
    private long teamTaskB;

    @BeforeEach
    void seed() {
        personalDependencyRepository.deleteAll();
        teamDependencyRepository.deleteAll();
        taskRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();

        Team team = new Team();
        team.setName("test-team");
        teamId = teamRepository.save(team).getId();

        Team otherTeam = new Team();
        otherTeam.setName("other-team");
        otherTeamId = teamRepository.save(otherTeam).getId();

        saveTeamMember(teamId, ADMIN_ID, TeamRole.ADMIN);

        personalA = taskRepository.save(personalTask(PERSONAL_USER, "个人-A")).getId();
        personalB = taskRepository.save(personalTask(PERSONAL_USER, "个人-B")).getId();
        taskRepository.save(personalTask(OTHER_USER, "他人任务"));

        teamTaskA = teamTaskRepository.save(teamTask(teamId, "团队-A")).getId();
        teamTaskB = teamTaskRepository.save(teamTask(teamId, "团队-B")).getId();
        teamTaskRepository.save(teamTask(otherTeamId, "他团队任务"));
    }

    @Nested
    @DisplayName("1. 环检测（taskId→dependsOnTaskId，拟加 (A,B) 前 DFS 从 B 到 A）")
    class CycleDetection {

        @Test
        void checker_dfsFromBtoA_beforeAddingAdependsOnB() {
            Map<Long, List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
            DependencyGraphChecker.addEdge(adjacency, personalB, personalA);

            assertThat(DependencyGraphChecker.wouldCreateCycle(personalA, personalB, adjacency))
                    .isTrue();
        }

        @Test
        void personalService_rejectsCycle_60306() {
            personalDependencyService.addDependency(PERSONAL_USER, personalB, personalA);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () ->
                                    personalDependencyService.addDependency(
                                            PERSONAL_USER, personalA, personalB));
            assertEquals(ErrorCode.DEPENDENCY_CYCLE, ex.getCode());
        }

        @Test
        void teamService_rejectsCycle_60306() {
            teamDependencyService.addDependency(ADMIN_ID, teamId, teamTaskB, teamTaskA);

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () ->
                                    teamDependencyService.addDependency(
                                            ADMIN_ID, teamId, teamTaskA, teamTaskB));
            assertEquals(ErrorCode.DEPENDENCY_CYCLE, ex.getCode());
        }
    }

    @Nested
    @DisplayName("2. DONE 前置校验（非 DONE 前置 → BLOCKED_BY_DEPENDENCY 60305）")
    class DonePredecessorCheck {

        @Test
        void personalUpdateTask_blocksDoneUntilPredecessorDone() {
            personalDependencyService.addDependency(PERSONAL_USER, personalA, personalB);

            assertEquals(
                    ErrorCode.BLOCKED_BY_DEPENDENCY,
                    assertThrows(
                                    BusinessException.class,
                                    () -> taskService.updateTask(PERSONAL_USER, personalA, doneTaskRequest()))
                            .getCode());

            Task pred = taskRepository.findById(personalB).orElseThrow();
            pred.setStatus(Task.Status.DONE);
            taskRepository.save(pred);

            taskService.updateTask(PERSONAL_USER, personalA, doneTaskRequest());
            assertEquals(Task.Status.DONE, taskRepository.findById(personalA).orElseThrow().getStatus());
        }

        @Test
        void teamUpdateTask_blocksDoneUntilPredecessorDone() {
            teamDependencyService.addDependency(ADMIN_ID, teamId, teamTaskA, teamTaskB);

            assertEquals(
                    ErrorCode.BLOCKED_BY_DEPENDENCY,
                    assertThrows(
                                    BusinessException.class,
                                    () ->
                                            teamTaskService.updateTask(
                                                    ADMIN_ID, teamId, teamTaskA, doneTeamTaskRequest()))
                            .getCode());
        }
    }

    @Nested
    @DisplayName("3. 跨 scope 拒绝（DEPENDENCY_NOT_SAME_SCOPE 60307）")
    class CrossScopeRejection {

        @Test
        void personal_cannotDependOnOtherUsersTask() {
            long otherTask =
                    taskRepository.findAll().stream()
                            .filter(t -> t.getUserId() == OTHER_USER)
                            .findFirst()
                            .orElseThrow()
                            .getId();

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () ->
                                    personalDependencyService.addDependency(
                                            PERSONAL_USER, personalA, otherTask));
            assertEquals(ErrorCode.DEPENDENCY_NOT_SAME_SCOPE, ex.getCode());
        }

        @Test
        void team_cannotDependOnOtherTeamsTask() {
            long otherTeamTask =
                    teamTaskRepository.findAll().stream()
                            .filter(t -> t.getTeamId() == otherTeamId)
                            .findFirst()
                            .orElseThrow()
                            .getId();

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () ->
                                    teamDependencyService.addDependency(
                                            ADMIN_ID, teamId, teamTaskA, otherTeamTask));
            assertEquals(ErrorCode.DEPENDENCY_NOT_SAME_SCOPE, ex.getCode());
        }
    }

    @Nested
    @DisplayName("4. 删除清理（removeAllRelations + DependencyImpactVO + 团队活动日志）")
    class DeleteCleanup {

        @Test
        void personalDelete_returnsImpactAndClearsEdges() {
            long personalC = taskRepository.save(personalTask(PERSONAL_USER, "个人-C")).getId();
            personalDependencyService.addDependency(PERSONAL_USER, personalA, personalB);
            personalDependencyService.addDependency(PERSONAL_USER, personalC, personalA);

            taskService.deleteTask(PERSONAL_USER, personalA);

            assertThat(taskRepository.findById(personalA)).isEmpty();
            assertThat(personalDependencyRepository.findByTaskId(personalA)).isEmpty();
            assertThat(personalDependencyRepository.findByDependsOnTaskId(personalA)).isEmpty();
        }

        @Test
        void teamDelete_recordsActivityLogWithImpact() {
            long teamC = teamTaskRepository.save(teamTask(teamId, "团队-C")).getId();
            teamDependencyService.addDependency(ADMIN_ID, teamId, teamTaskA, teamTaskB);
            teamDependencyService.addDependency(ADMIN_ID, teamId, teamC, teamTaskA);

            teamTaskService.deleteTask(ADMIN_ID, teamId, teamTaskA);

            assertThat(teamTaskRepository.findById(teamTaskA)).isEmpty();
            verify(activityLogService)
                    .record(
                            eq(teamId),
                            eq(ADMIN_ID),
                            eq("TASK_DELETED"),
                            eq("TEAM_TASK"),
                            eq(teamTaskA),
                            eq(
                                    "{\"removedAsSuccessor\":1,\"removedAsPredecessor\":1,\"totalRemoved\":2}"));
        }

        @Test
        void removeAllRelations_returnsDependencyImpactVO() {
            teamDependencyService.addDependency(ADMIN_ID, teamId, teamTaskA, teamTaskB);

            DependencyImpactVO impact =
                    teamDependencyService.removeAllRelations(teamId, teamTaskA);

            assertThat(impact.getRemovedAsSuccessor()).isEqualTo(1);
            assertThat(impact.getRemovedAsPredecessor()).isZero();
            assertThat(impact.getTotalRemoved()).isEqualTo(1);
        }
    }

    private void saveTeamMember(long teamId, long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    private static Task personalTask(long userId, String title) {
        Task task = new Task();
        task.setUserId(userId);
        task.setTitle(title);
        task.setStatus(Task.Status.TODO);
        task.setPriority(Task.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }

    private static TeamTask teamTask(long teamId, String title) {
        TeamTask task = new TeamTask();
        task.setTeamId(teamId);
        task.setCreatorId(ADMIN_ID);
        task.setTitle(title);
        task.setStatus(TeamTask.Status.TODO);
        task.setPriority(TeamTask.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return task;
    }

    private static TaskRequest doneTaskRequest() {
        TaskRequest req = new TaskRequest();
        req.setTitle("完成");
        req.setStatus(Task.Status.DONE);
        req.setPriority(Task.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }

    private static TeamTaskRequest doneTeamTaskRequest() {
        TeamTaskRequest req = new TeamTaskRequest();
        req.setTitle("完成");
        req.setStatus(TeamTask.Status.DONE);
        req.setPriority(TeamTask.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }
}
