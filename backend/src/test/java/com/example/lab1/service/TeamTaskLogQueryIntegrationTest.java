package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskLogRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.service.impl.TaskOperationLogServiceImpl;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

/**
 * {@link TaskOperationLogServiceImpl#listTeamTaskLogs} 与 H2 的集成验证。
 */
@DataJpaTest
@Import({TaskOperationLogServiceImpl.class, TeamPermissionServiceImpl.class})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("团队任务日志查询 Service 集成测试")
class TeamTaskLogQueryIntegrationTest {

    @Autowired private TaskOperationLogServiceImpl logService;
    @Autowired private TeamTaskRepository teamTaskRepository;
    @Autowired private TeamTaskLogRepository teamTaskLogRepository;
    @Autowired private TeamMemberRepository teamMemberRepository;
    @Autowired private TeamRepository teamRepository;
    @Autowired private UserRepository userRepository;

    private long teamId;
    private long memberUserId;
    private long outsiderUserId;

    @BeforeEach
    void seed() {
        teamTaskLogRepository.deleteAll();
        teamTaskRepository.deleteAll();
        teamMemberRepository.deleteAll();
        teamRepository.deleteAll();
        userRepository.deleteAll();

        memberUserId = userRepository.save(user("query_member")).getId();
        outsiderUserId = userRepository.save(user("query_outsider")).getId();

        Team team = new Team();
        team.setName("query-team");
        teamId = teamRepository.save(team).getId();

        saveMember(memberUserId, TeamRole.MEMBER);
    }

    @Nested
    @DisplayName("功能正确性")
    class FunctionalCorrectness {

        @Test
        void member_listsPersistedLogsInDescOrder() {
            long taskId = saveTask("排序任务");
            logService.recordTeamTaskAction(
                    teamId,
                    memberUserId,
                    taskId,
                    TaskLogAction.TASK_CREATED,
                    TaskLogTargetType.TEAM_TASK,
                    "排序任务",
                    "创建了任务",
                    null);
            logService.recordTeamTaskAction(
                    teamId,
                    memberUserId,
                    taskId,
                    TaskLogAction.TASK_STATUS_CHANGED,
                    TaskLogTargetType.TEAM_TASK,
                    "排序任务",
                    "状态变更",
                    "{\"oldStatus\":\"TODO\",\"newStatus\":\"IN_PROGRESS\"}");

            List<TaskLogVO> logs = logService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(2, logs.size());
            assertEquals(TaskLogAction.TASK_STATUS_CHANGED, logs.get(0).getAction());
            assertEquals(TaskLogAction.TASK_CREATED, logs.get(1).getAction());
            assertEquals("排序任务", logs.get(0).getTaskTitleSnapshot());
        }
    }

    @Nested
    @DisplayName("边界与权限")
    class BoundaryAndPermissions {

        @Test
        void emptyTask_returnsEmptyList() {
            long taskId = saveTask("无日志");

            List<TaskLogVO> logs = logService.listTeamTaskLogs(memberUserId, teamId, taskId, 20);

            assertEquals(0, logs.size());
        }

        @Test
        void limit_respectsPageSize() {
            long taskId = saveTask("分页");
            for (int i = 0; i < 3; i++) {
                logService.recordTeamTaskAction(
                        teamId,
                        memberUserId,
                        taskId,
                        TaskLogAction.TASK_STATUS_CHANGED,
                        TaskLogTargetType.TEAM_TASK,
                        "分页",
                        "第" + i,
                        null);
            }

            assertEquals(2, logService.listTeamTaskLogs(memberUserId, teamId, taskId, 2).size());
        }

        @Test
        void outsider_throwsNotTeamMember() {
            long taskId = saveTask("越权");

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> logService.listTeamTaskLogs(outsiderUserId, teamId, taskId, 20));

            assertEquals(ErrorCode.NOT_TEAM_MEMBER, ex.getCode());
        }

        @Test
        void taskFromOtherTeam_throwsNotFound() {
            Team other = new Team();
            other.setName("other");
            long otherTeamId = teamRepository.save(other).getId();
            TeamTask otherTask = new TeamTask();
            otherTask.setTeamId(otherTeamId);
            otherTask.setCreatorId(memberUserId);
            otherTask.setTitle("他团队");
            otherTask.setStatus(TeamTask.Status.TODO);
            otherTask.setPriority(TeamTask.Priority.MEDIUM);
            otherTask.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
            long otherTaskId = teamTaskRepository.save(otherTask).getId();

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> logService.listTeamTaskLogs(memberUserId, teamId, otherTaskId, 20));

            assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        }
    }

    @Nested
    @DisplayName("红灯测试")
    class RedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：limit=0 时不应返回全部日志")
        void zeroLimit_shouldNotReturnAllLogs() {
            long taskId = saveTask("零 limit");
            logService.recordTeamTaskAction(
                    teamId,
                    memberUserId,
                    taskId,
                    TaskLogAction.TASK_CREATED,
                    TaskLogTargetType.TEAM_TASK,
                    "零 limit",
                    "创建了任务",
                    null);

            assertEquals(0, logService.listTeamTaskLogs(memberUserId, teamId, taskId, 0).size());
        }
    }

    private long saveTask(String title) {
        TeamTask task = new TeamTask();
        task.setTeamId(teamId);
        task.setCreatorId(memberUserId);
        task.setTitle(title);
        task.setStatus(TeamTask.Status.TODO);
        task.setPriority(TeamTask.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
        return teamTaskRepository.save(task).getId();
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
}
