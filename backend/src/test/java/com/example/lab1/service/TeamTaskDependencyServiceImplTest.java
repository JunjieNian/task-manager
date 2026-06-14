package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TeamDependencyVO;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.TeamTaskDependency;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;

import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
@DisplayName("TeamTaskDependencyService 单元测试")
class TeamTaskDependencyServiceImplTest {

    private static final long TEAM_ID = 100L;
    private static final long OTHER_TEAM_ID = 200L;
    private static final long ADMIN_ID = 1L;
    private static final long MEMBER_ID = 2L;
    private static final long TASK_A = 10L;
    private static final long TASK_B = 20L;
    private static final long TASK_C = 30L;

    @Mock private TeamTaskDependencyRepository dependencyRepository;
    @Mock private TeamTaskRepository teamTaskRepository;
    @Mock private TeamPermissionService teamPermissionService;
    @Mock private ActivityLogService activityLogService;
    @Mock private TaskOperationLogService taskOperationLogService;
    @Mock private CurrentUserIdProvider currentUserIdProvider;
    @InjectMocks private TeamTaskDependencyServiceImpl service;

    @Nested
    @DisplayName("1. addDependency")
    class AddDependency {

        @Test
        void admin_success_persistsWithTeamId() {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
            when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                            TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(Optional.empty());
            when(dependencyRepository.findByTeamId(TEAM_ID)).thenReturn(List.of());

            TeamTaskDependency saved = new TeamTaskDependency();
            saved.setId(50L);
            when(dependencyRepository.save(any(TeamTaskDependency.class))).thenReturn(saved);

            long id = service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B);

            assertEquals(50L, id);
            verify(teamPermissionService).requireAdmin(TEAM_ID, ADMIN_ID);
            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(ADMIN_ID),
                            eq(TASK_A),
                            eq(TaskLogAction.TASK_DEPENDENCY_ADDED),
                            eq(TaskLogTargetType.TASK_DEPENDENCY),
                            eq("t"),
                            eq("添加了前置任务依赖"),
                            eq("{\"dependsOnTaskId\":20,\"dependsOnTitle\":\"t\"}"));
            ArgumentCaptor<TeamTaskDependency> captor =
                    ArgumentCaptor.forClass(TeamTaskDependency.class);
            verify(dependencyRepository).save(captor.capture());
            assertEquals(TEAM_ID, captor.getValue().getTeamId());
        }

        @Test
        void member_throwsRequireAdmin() {
            doThrow(new BusinessException(ErrorCode.REQUIRE_ADMIN, "需要管理员或拥有者权限"))
                    .when(teamPermissionService)
                    .requireAdmin(TEAM_ID, MEMBER_ID);

            assertEquals(
                    ErrorCode.REQUIRE_ADMIN,
                    assertThrows(
                                    BusinessException.class,
                                    () -> service.addDependency(MEMBER_ID, TEAM_ID, TASK_A, TASK_B))
                            .getCode());
        }

        @Test
        void reverseEdgeInTeam_throwsCycle() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
            when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                            TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(Optional.empty());

            TeamTaskDependency bToA = edge(TEAM_ID, TASK_B, TASK_A);
            when(dependencyRepository.findByTeamId(TEAM_ID)).thenReturn(List.of(bToA));

            assertEquals(
                    ErrorCode.DEPENDENCY_CYCLE,
                    assertThrows(
                                    BusinessException.class,
                                    () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                            .getCode());
        }

        @Test
        void doneTask_cannotAddPendingPredecessor() {
            TeamTask doneTask = teamTask(TASK_A, TEAM_ID);
            doneTask.setStatus(TeamTask.Status.DONE);
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(doneTask));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));

            assertEquals(
                    ErrorCode.BLOCKED_BY_DEPENDENCY,
                    assertThrows(
                                    BusinessException.class,
                                    () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                            .getCode());
        }

        @Test
        void duplicateInsertRace_translatesToConflict() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            TeamTask doneTask = teamTask(TASK_B, TEAM_ID);
            doneTask.setStatus(TeamTask.Status.DONE);
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(doneTask));
            when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                            TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(Optional.empty());
            when(dependencyRepository.findByTeamId(TEAM_ID)).thenReturn(List.of());
            when(dependencyRepository.save(any(TeamTaskDependency.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate"));

            assertEquals(
                    ErrorCode.CONFLICT,
                    assertThrows(
                                    BusinessException.class,
                                    () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                            .getCode());
        }
    }

    @Nested
    @DisplayName("2. listDependencies")
    class ListDependencies {

        @Test
        void member_listsPredecessorsInTeam() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));

            TeamTaskDependency dep = edge(TEAM_ID, TASK_A, TASK_B);
            dep.setId(1L);
            dep.setCreatedAt(LocalDateTime.of(2026, 5, 1, 12, 0));
            when(dependencyRepository.findByTeamIdAndTaskId(TEAM_ID, TASK_A))
                    .thenReturn(List.of(dep));

            TeamTask predecessor = teamTask(TASK_B, TEAM_ID);
            predecessor.setTitle("前置");
            predecessor.setStatus(TeamTask.Status.IN_PROGRESS);
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(predecessor));

            List<TeamDependencyVO> list = service.listDependencies(MEMBER_ID, TEAM_ID, TASK_A);

            verify(teamPermissionService).requireMembership(TEAM_ID, MEMBER_ID);
            assertEquals(1, list.size());
            assertEquals(TEAM_ID, list.get(0).getTeamId());
            assertEquals("前置", list.get(0).getDependsOnTitle());
        }
    }

    @Nested
    @DisplayName("3. removeDependency")
    class RemoveDependency {

        @Test
        void admin_deletesEdge() {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
            TeamTaskDependency dep = edge(TEAM_ID, TASK_A, TASK_B);
            when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                            TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(Optional.of(dep));

            service.removeDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B);

            verify(dependencyRepository).delete(dep);
        }
    }

    @Nested
    @DisplayName("4. blocksDone — requireAllPredecessorsDone")
    class BlocksDone {

        @Test
        void blocksWhenPredecessorNotDone() {
            TeamTaskDependency dep = edge(TEAM_ID, TASK_A, TASK_B);
            when(dependencyRepository.findByTeamIdAndTaskId(TEAM_ID, TASK_A))
                    .thenReturn(List.of(dep));

            TeamTask todo = teamTask(TASK_B, TEAM_ID);
            todo.setStatus(TeamTask.Status.TODO);
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(todo));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.requireAllPredecessorsDone(TEAM_ID, TASK_A));
            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, ex.getCode());
        }
    }

    @Nested
    @DisplayName("5. removeAllRelations")
    class RemoveAllRelations {

        @Test
        void deletesByTeamAndTask_returnsCounts() {
            when(dependencyRepository.findByTeamIdAndTaskId(TEAM_ID, TASK_A))
                    .thenReturn(List.of(edge(TEAM_ID, TASK_A, TASK_B)));
            when(dependencyRepository.findByTeamIdAndDependsOnTaskId(TEAM_ID, TASK_A))
                    .thenReturn(List.of(edge(TEAM_ID, TASK_C, TASK_A)));

            DependencyImpactVO impact = service.removeAllRelations(TEAM_ID, TASK_A);

            assertEquals(2, impact.getTotalRemoved());
            verify(dependencyRepository).deleteAllRelationsByTaskId(TEAM_ID, TASK_A);
        }
    }

    @Nested
    @DisplayName("2. task / dependsOnTask 同 team")
    class SameTeamValidation {

        @Test
        void addDependency_dependsOnInOtherTeam_throwsNotSameScope() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.empty());
            when(teamTaskRepository.findById(TASK_B))
                    .thenReturn(Optional.of(teamTask(TASK_B, OTHER_TEAM_ID)));

            assertEquals(
                    ErrorCode.DEPENDENCY_NOT_SAME_SCOPE,
                    assertThrows(
                                    BusinessException.class,
                                    () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                            .getCode());
        }

        @Test
        void addDependency_successorNotInTeam_throwsTeamTaskNotFound() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.empty());

            assertEquals(
                    ErrorCode.TEAM_TASK_NOT_FOUND,
                    assertThrows(
                                    BusinessException.class,
                                    () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
                            .getCode());
        }

        @Test
        void listDependencies_taskInWrongTeam_throwsTeamTaskNotFound() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.empty());

            assertEquals(
                    ErrorCode.TEAM_TASK_NOT_FOUND,
                    assertThrows(
                                    BusinessException.class,
                                    () -> service.listDependencies(MEMBER_ID, TEAM_ID, TASK_A))
                            .getCode());
        }
    }

    @Nested
    @DisplayName("Lab4-final — 依赖变更操作日志")
    class DependencyOperationLog {

        @Test
        void removeDependency_recordsTaskDependencyRemoved() {
            when(currentUserIdProvider.currentUserId()).thenReturn(ADMIN_ID);
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
            when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                            TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(Optional.of(edge(TEAM_ID, TASK_A, TASK_B)));

            service.removeDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B);

            verify(taskOperationLogService)
                    .recordTeamTaskAction(
                            eq(TEAM_ID),
                            eq(ADMIN_ID),
                            eq(TASK_A),
                            eq(TaskLogAction.TASK_DEPENDENCY_REMOVED),
                            eq(TaskLogTargetType.TASK_DEPENDENCY),
                            eq("t"),
                            eq("移除了前置任务依赖"),
                            eq("{\"dependsOnTaskId\":20,\"dependsOnTitle\":\"t\"}"));
            verify(dependencyRepository).delete(any(TeamTaskDependency.class));
        }

        @Test
        void addDependency_cycleRejected_doesNotRecordLog() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
            when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                            TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(Optional.empty());
            when(dependencyRepository.findByTeamId(TEAM_ID))
                    .thenReturn(List.of(edge(TEAM_ID, TASK_B, TASK_A)));

            assertThrows(
                    BusinessException.class,
                    () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B));

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_DEPENDENCY_ADDED),
                            any(),
                            any(),
                            any(),
                            any());
        }

        @Test
        void removeDependency_notFound_doesNotRecordLog() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
            when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                            TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(Optional.empty());

            assertThrows(
                    BusinessException.class,
                    () -> service.removeDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B));

            verify(taskOperationLogService, never())
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_DEPENDENCY_REMOVED),
                            any(),
                            any(),
                            any(),
                            any());
        }
    }

    @Nested
    @DisplayName("红灯测试")
    class RedLight {

        @Test
        @org.junit.jupiter.api.Disabled("红灯：依赖日志写入失败时 addDependency 应整笔回滚")
        void addDependency_logWriteFails_shouldNotPersistEdge() {
            when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
            when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
                    .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
            when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                            TEAM_ID, TASK_A, TASK_B))
                    .thenReturn(Optional.empty());
            when(dependencyRepository.findByTeamId(TEAM_ID)).thenReturn(List.of());
            doThrow(new RuntimeException("log failed"))
                    .when(taskOperationLogService)
                    .recordTeamTaskAction(
                            anyLong(),
                            anyLong(),
                            anyLong(),
                            eq(TaskLogAction.TASK_DEPENDENCY_ADDED),
                            any(),
                            any(),
                            any(),
                            any());

            assertThrows(
                    RuntimeException.class,
                    () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B));

            verify(dependencyRepository, never()).save(any());
        }
    }

    private static TeamTask teamTask(long id, long teamId) {
        TeamTask task = new TeamTask();
        task.setId(id);
        task.setTeamId(teamId);
        task.setCreatorId(ADMIN_ID);
        task.setTitle("t");
        task.setStatus(TeamTask.Status.TODO);
        task.setPriority(TeamTask.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59));
        return task;
    }

    private static TeamTaskDependency edge(long teamId, long taskId, long dependsOn) {
        TeamTaskDependency e = new TeamTaskDependency();
        e.setTeamId(teamId);
        e.setTaskId(taskId);
        e.setDependsOnTaskId(dependsOn);
        return e;
    }
}
