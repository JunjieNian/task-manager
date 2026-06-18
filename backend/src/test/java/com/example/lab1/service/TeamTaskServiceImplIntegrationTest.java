package com.example.lab1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;
import com.example.lab1.service.impl.TeamTaskServiceImpl;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

/**
 * {@link TeamTaskServiceImpl} 与真实 {@link TeamTaskDependencyServiceImpl} 的集成测试（H2）。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamPermissionServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("TeamTaskServiceImpl 集成测试（H2 + 依赖 Service）")
class TeamTaskServiceImplIntegrationTest {

    private static final long ADMIN_ID = 1L;
    private static final long ASSIGNEE_ID = 2L;

    private long teamId;

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TeamTaskDependencyServiceImpl dependencyService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskDependencyRepository dependencyRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private TaskOperationLogService taskOperationLogService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private long taskA;
    private long taskB;

    @BeforeEach
    void seed() {
        dependencyRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();

        Team team = new Team();
        team.setName("test-team");
        teamId = teamRepository.save(team).getId();

        saveMember(ADMIN_ID, TeamRole.ADMIN);
        saveMember(ASSIGNEE_ID, TeamRole.MEMBER);

        taskA = teamTaskRepository.save(newTeamTask("集成-A", ASSIGNEE_ID)).getId();
        taskB = teamTaskRepository.save(newTeamTask("集成-B", null)).getId();
    }

    @Nested
    @DisplayName("updateTask — DONE 前置校验")
    class UpdateTaskDoneCheck {

        @Test
        void admin_blocksDoneUntilPredecessorComplete() {
            dependencyService.addDependency(ADMIN_ID, teamId, taskA, taskB);

            BusinessException blocked =
                    assertThrows(
                            BusinessException.class,
                            () -> teamTaskService.updateTask(ADMIN_ID, teamId, taskA, doneRequest()));
            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, blocked.getCode());

            TeamTask predecessor = teamTaskRepository.findById(taskB).orElseThrow();
            predecessor.setStatus(TeamTask.Status.DONE);
            teamTaskRepository.save(predecessor);

            teamTaskService.updateTask(ADMIN_ID, teamId, taskA, doneRequest());

            assertEquals(
                    TeamTask.Status.DONE,
                    teamTaskRepository.findById(taskA).orElseThrow().getStatus());
        }
    }

    @Nested
    @DisplayName("patchStatus — DONE 前置校验")
    class PatchStatusDoneCheck {

        @Test
        void assignee_blocksDoneUntilPredecessorComplete() {
            dependencyService.addDependency(ADMIN_ID, teamId, taskA, taskB);

            UpdateTeamTaskStatusRequest req = new UpdateTeamTaskStatusRequest();
            req.setStatus(TeamTask.Status.DONE);

            assertThrows(
                    BusinessException.class,
                    () -> teamTaskService.patchStatus(ASSIGNEE_ID, teamId, taskA, req));

            TeamTask predecessor = teamTaskRepository.findById(taskB).orElseThrow();
            predecessor.setStatus(TeamTask.Status.DONE);
            teamTaskRepository.save(predecessor);

            teamTaskService.patchStatus(ASSIGNEE_ID, teamId, taskA, req);

            assertEquals(
                    TeamTask.Status.DONE,
                    teamTaskRepository.findById(taskA).orElseThrow().getStatus());
        }
    }

    @Nested
    @DisplayName("deleteTask — 先清依赖再删任务")
    class DeleteTaskDependencyCleanup {

        @Test
        void admin_clearsEdgesThenRemovesTask() {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            long taskC = teamTaskRepository.save(newTeamTask("集成-C", null)).getId();
            dependencyService.addDependency(ADMIN_ID, teamId, taskA, taskB);
            dependencyService.addDependency(ADMIN_ID, teamId, taskC, taskA);

            teamTaskService.deleteTask(ADMIN_ID, teamId, taskA);

            assertThat(teamTaskRepository.findById(taskA)).isEmpty();
            assertThat(dependencyRepository.findByTeamIdAndTaskId(teamId, taskA)).isEmpty();
            assertThat(dependencyRepository.findByTeamIdAndDependsOnTaskId(teamId, taskA))
                    .isEmpty();

            verify(activityLogService)
                    .record(
                            eq(teamId),
                            eq(ADMIN_ID),
                            eq("TASK_DELETED"),
                            eq("TEAM_TASK"),
                            eq(taskA),
                            eq(
                                    "{\"removedAsSuccessor\":1,\"removedAsPredecessor\":1,\"totalRemoved\":2}"));
            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(teamId),
                            eq(ADMIN_ID),
                            eq(taskA),
                            eq(com.example.lab1.entity.TaskLogAction.TASK_DELETED),
                            eq(com.example.lab1.entity.TaskLogTargetType.TEAM_TASK),
                            org.mockito.ArgumentMatchers.anyString(),
                            eq("删除了任务"),
                            eq(null));
        }
    }

    private void saveMember(long userId, TeamRole role) {
        TeamMember member = new TeamMember();
        member.setTeamId(teamId);
        member.setUserId(userId);
        member.setRole(role);
        teamMemberRepository.save(member);
    }

    private TeamTask newTeamTask(String title, Long assigneeId) {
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

    private static TeamTaskRequest doneRequest() {
        TeamTaskRequest req = new TeamTaskRequest();
        req.setTitle("完成");
        req.setStatus(TeamTask.Status.DONE);
        req.setPriority(TeamTask.Priority.MEDIUM);
        req.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return req;
    }
}
