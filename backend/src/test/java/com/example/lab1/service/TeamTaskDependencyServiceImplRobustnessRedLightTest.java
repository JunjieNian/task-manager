package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.TeamTaskDependency;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TaskOperationLogService;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

@ExtendWith(MockitoExtension.class)
@DisplayName("TeamTaskDependencyService 鲁棒性 / 红灯测试")
class TeamTaskDependencyServiceImplRobustnessRedLightTest {

  private static final long TEAM_ID = 100L;
  private static final long OTHER_TEAM_ID = 200L;
  private static final long ADMIN_ID = 1L;
  private static final long TASK_A = 10L;
  private static final long TASK_B = 20L;
  private static final long TASK_C = 30L;
  private static final long TASK_D = 40L;

  @Mock private TeamTaskDependencyRepository dependencyRepository;
  @Mock private TeamTaskRepository teamTaskRepository;
  @Mock private TeamPermissionService teamPermissionService;
  @Mock private ActivityLogService activityLogService;
  @Mock private TaskOperationLogService taskOperationLogService;
  @Mock private CurrentUserIdProvider currentUserIdProvider;
  @InjectMocks private TeamTaskDependencyServiceImpl service;

  @Nested
  @DisplayName("权限与隔离")
  class PermissionIsolation {

    @Test
    void listDependencies_notMember_throwsBeforeQuery() {
      doThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"))
          .when(teamPermissionService)
          .requireMembership(TEAM_ID, ADMIN_ID);

      assertEquals(
          ErrorCode.NOT_TEAM_MEMBER,
          assertThrows(
                  BusinessException.class,
                  () -> service.listDependencies(ADMIN_ID, TEAM_ID, TASK_A))
              .getCode());
      verify(dependencyRepository, never()).findByTeamIdAndTaskId(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong());
    }

    @Test
    void addDependency_notMember_neverSaves() {
      doThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"))
          .when(teamPermissionService)
          .requireAdmin(TEAM_ID, ADMIN_ID);

      assertThrows(
          BusinessException.class, () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B));
      verify(dependencyRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }
  }

  @Nested
  @DisplayName("同 team 与环检测")
  class SameTeamAndCycle {

    @Test
    void addDependency_dependsOnMissing_throwsTeamTaskNotFound() {
      when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
          .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
      when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID)).thenReturn(Optional.empty());
      when(teamTaskRepository.findById(TASK_B)).thenReturn(Optional.empty());

      assertEquals(
          ErrorCode.TEAM_TASK_NOT_FOUND,
          assertThrows(
                  BusinessException.class,
                  () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
              .getCode());
    }

    @Test
    void addDependency_chainInTeam_closingEdge_throwsCycle() {
      when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
          .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
      when(teamTaskRepository.findByIdAndTeamId(TASK_D, TEAM_ID))
          .thenReturn(Optional.of(teamTask(TASK_D, TEAM_ID)));
      when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
              TEAM_ID, TASK_A, TASK_D))
          .thenReturn(Optional.empty());
      when(dependencyRepository.findByTeamId(TEAM_ID))
          .thenReturn(
              List.of(
                  edge(TASK_D, TASK_C),
                  edge(TASK_C, TASK_B),
                  edge(TASK_B, TASK_A)));

      assertEquals(
          ErrorCode.DEPENDENCY_CYCLE,
          assertThrows(
                  BusinessException.class,
                  () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_D))
              .getCode());
    }

    @Test
    void addDependency_duplicateInTeam_throwsConflict() {
      when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
          .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
      when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
          .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
      when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
              TEAM_ID, TASK_A, TASK_B))
          .thenReturn(Optional.of(edge(TASK_A, TASK_B)));

      assertEquals(
          ErrorCode.CONFLICT,
          assertThrows(
                  BusinessException.class,
                  () -> service.addDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
              .getCode());
    }
  }

  @Nested
  @DisplayName("blocksDone / removeAllRelations 边界")
  class BlocksDoneAndCleanup {

    @Test
    void requireAllPredecessorsDone_noEdges_passes() {
      when(dependencyRepository.findByTeamIdAndTaskId(TEAM_ID, TASK_A))
          .thenReturn(List.of());
      service.requireAllPredecessorsDone(TEAM_ID, TASK_A);
    }

    @Test
    void removeDependency_missingEdge_throwsNotFound() {
      when(teamTaskRepository.findByIdAndTeamId(TASK_A, TEAM_ID))
          .thenReturn(Optional.of(teamTask(TASK_A, TEAM_ID)));
      when(teamTaskRepository.findByIdAndTeamId(TASK_B, TEAM_ID))
          .thenReturn(Optional.of(teamTask(TASK_B, TEAM_ID)));
      when(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
              TEAM_ID, TASK_A, TASK_B))
          .thenReturn(Optional.empty());

      assertEquals(
          ErrorCode.DEPENDENCY_NOT_FOUND,
          assertThrows(
                  BusinessException.class,
                  () -> service.removeDependency(ADMIN_ID, TEAM_ID, TASK_A, TASK_B))
              .getCode());
    }
  }

  @Nested
  @DisplayName("红灯（待决）")
  class RedLight {

    @Test
    @Disabled("红灯：跨团队边不应参与本团队环检测以外的副作用，待明确是否过滤 findByTeamId")
    void cycleCheck_shouldIgnoreEdgesFromOtherTeamsInGlobalScan() {
      // 当前实现已按 findByTeamId(teamId) 构图，本用例作文档化占位
    }

    @Test
    @Disabled("红灯：删除团队任务时 activityLog 由 TeamTaskService 写入，依赖 Service 是否也要记日志待产品确认")
    void removeAllRelations_shouldWriteActivityLog() {
      // 启用前需 ActivityLogServiceImpl 落地
    }
  }

  private static TeamTask teamTask(long id, long teamId) {
    TeamTask t = new TeamTask();
    t.setId(id);
    t.setTeamId(teamId);
    t.setCreatorId(ADMIN_ID);
    t.setTitle("t");
    t.setStatus(TeamTask.Status.TODO);
    t.setPriority(TeamTask.Priority.MEDIUM);
    return t;
  }

  private static TeamTaskDependency edge(long taskId, long dependsOn) {
    return edge(TEAM_ID, taskId, dependsOn);
  }

  private static TeamTaskDependency edge(long teamId, long taskId, long dependsOn) {
    TeamTaskDependency e = new TeamTaskDependency();
    e.setTeamId(teamId);
    e.setTaskId(taskId);
    e.setDependsOnTaskId(dependsOn);
    return e;
  }
}
