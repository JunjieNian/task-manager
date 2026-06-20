package com.example.lab1.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.when;

import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.User;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.NotificationService;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;
import com.example.lab1.service.impl.TeamLifecycleServiceImpl;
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

import java.time.LocalDateTime;

/**
 * Lab4-final：团队任务依赖变更与成员离队 unassign 操作日志集成测试。
 */
@DataJpaTest
@Import({
    TeamTaskServiceImpl.class,
    TeamTaskDependencyServiceImpl.class,
    TeamLifecycleServiceImpl.class,
    TeamPermissionServiceImpl.class,
    TaskOperationLogServiceImpl.class
})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("Lab4-final 依赖变更与离队 unassign 日志 — 集成")
class Lab4TeamTaskDependencyAndLeaveLogIntegrationTest {

    @Autowired private TeamTaskServiceImpl teamTaskService;
    @Autowired private TeamTaskDependencyServiceImpl dependencyService;
    @Autowired private TeamLifecycleServiceImpl teamLifecycleService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;

    @MockBean private ActivityLogService activityLogService;
    @MockBean private NotificationService notificationService;
    @MockBean private CurrentUserIdProvider currentUserIdProvider;

    private long teamId;
    private long adminUserId;
    private long memberUserId;
    private long ownerUserId;

    @BeforeEach
    void seed() {
        teamTaskLogRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        adminUserId = userRepository.save(user("dep_admin")).getId();
        memberUserId = userRepository.save(user("dep_member")).getId();
        ownerUserId = userRepository.save(user("dep_owner")).getId();

        Team team = new Team();
        team.setName("dep-leave-log-team");
        teamId = teamRepository.save(team).getId();

        saveMember(ownerUserId, TeamRole.OWNER);
        saveMember(adminUserId, TeamRole.ADMIN);
        saveMember(memberUserId, TeamRole.MEMBER);
    }

    @Nested
    @DisplayName("依赖变更日志")
    class DependencyChangeLogs {

        @Test
        void addAndRemoveDependency_persistsBothLogTypes() {
            when(currentUserIdProvider.currentUserId()).thenReturn(adminUserId);
            long taskA = teamTaskService.createTask(adminUserId, teamId, sampleRequest("后继任务"));
            long taskB = teamTaskService.createTask(adminUserId, teamId, sampleRequest("前置任务"));

            dependencyService.addDependency(adminUserId, teamId, taskA, taskB);
            dependencyService.removeDependency(adminUserId, teamId, taskA, taskB);

            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_DEPENDENCY_ADDED)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            log -> {
                                assertEquals(taskA, log.getTaskId());
                                assertEquals("添加了前置任务依赖", log.getSummary());
                                assertThat(log.getDetailJson()).contains("\"dependsOnTaskId\":" + taskB);
                            });
            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_DEPENDENCY_REMOVED)
                    .hasSize(1);
        }
    }

    @Nested
    @DisplayName("成员离队 unassign 日志 — TC-07")
    class MemberLeaveUnassignLogs {

        @Test
        void memberLeave_unassignsTaskAndWritesUnassignedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(memberUserId);
            long taskId =
                    teamTaskService.createTask(
                            adminUserId, teamId, sampleRequest("离队 unassign", memberUserId));

            teamLifecycleService.leaveTeam(teamId, memberUserId);

            assertThat(teamTaskRepository.findById(taskId))
                    .isPresent()
                    .get()
                    .extracting(TeamTask::getAssigneeId)
                    .isNull();
            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            log -> {
                                assertEquals(taskId, log.getTaskId());
                                assertEquals(memberUserId, log.getActorId());
                                assertEquals("因成员离开取消任务指派", log.getSummary());
                                assertThat(log.getDetailJson()).contains("\"trigger\":\"MEMBER_LEFT\"");
                            });
        }

        @Test
        void ownerRemoveMember_unassignsTaskAndWritesUnassignedLog() {
            when(currentUserIdProvider.currentUserId()).thenReturn(ownerUserId);
            long taskId =
                    teamTaskService.createTask(
                            adminUserId, teamId, sampleRequest("移除 unassign", memberUserId));

            teamLifecycleService.removeMember(teamId, ownerUserId, memberUserId);

            assertThat(teamTaskRepository.findById(taskId))
                    .isPresent()
                    .get()
                    .extracting(TeamTask::getAssigneeId)
                    .isNull();
            assertThat(teamTaskLogRepository.findAll())
                    .filteredOn(log -> log.getAction() == TaskLogAction.TASK_UNASSIGNED_BY_MEMBER_LEAVE)
                    .hasSize(1)
                    .first()
                    .satisfies(
                            log -> {
                                assertEquals(ownerUserId, log.getActorId());
                                assertEquals("因成员被移除取消任务指派", log.getSummary());
                                assertThat(log.getDetailJson()).contains("\"trigger\":\"MEMBER_REMOVED\"");
                            });
        }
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
