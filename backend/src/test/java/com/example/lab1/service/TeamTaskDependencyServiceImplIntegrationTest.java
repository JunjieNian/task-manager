package com.example.lab1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TeamDependencyVO;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.TeamTaskDependency;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.impl.TeamPermissionServiceImpl;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;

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

@DataJpaTest
@Import({TeamTaskDependencyServiceImpl.class, TeamPermissionServiceImpl.class})
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("TeamTaskDependencyService 集成测试（H2）")
class TeamTaskDependencyServiceImplIntegrationTest {

  private static final long TEAM_ID = 100L;
  private static final long OTHER_TEAM_ID = 200L;
  private static final long ADMIN_ID = 1L;
  private static final long MEMBER_ID = 2L;

  @Autowired private TeamTaskDependencyServiceImpl service;
  @Autowired private TeamTaskRepository teamTaskRepository;
  @Autowired private TeamTaskDependencyRepository dependencyRepository;
  @Autowired private TeamMemberRepository teamMemberRepository;

  @MockBean private ActivityLogService activityLogService;

  private long taskA;
  private long taskB;

  @BeforeEach
  void seed() {
    dependencyRepository.deleteAll();
    teamTaskRepository.deleteAll();
    teamMemberRepository.deleteAll();

    saveMember(TEAM_ID, ADMIN_ID, TeamRole.ADMIN);
    saveMember(TEAM_ID, MEMBER_ID, TeamRole.MEMBER);

    taskA = teamTaskRepository.save(newTeamTask(TEAM_ID, "集成-A")).getId();
    taskB = teamTaskRepository.save(newTeamTask(TEAM_ID, "集成-B")).getId();
  }

  @Nested
  @DisplayName("1. addDependency")
  class AddDependency {

    @Test
    void admin_persistsInTeam() {
      long edgeId = service.addDependency(ADMIN_ID, TEAM_ID, taskA, taskB);
      assertThat(edgeId).isPositive();
      assertThat(dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
              TEAM_ID, taskA, taskB))
          .isPresent();
    }

    @Test
    void member_forbidden() {
      BusinessException ex =
          assertThrows(
              BusinessException.class,
              () -> service.addDependency(MEMBER_ID, TEAM_ID, taskA, taskB));
      assertEquals(ErrorCode.REQUIRE_ADMIN, ex.getCode());
    }
  }

  @Nested
  @DisplayName("2. listDependencies")
  class ListDependencies {

    @Test
    void member_readsDependencies() {
      service.addDependency(ADMIN_ID, TEAM_ID, taskA, taskB);

      List<TeamDependencyVO> list = service.listDependencies(MEMBER_ID, TEAM_ID, taskA);

      assertThat(list).hasSize(1);
      assertThat(list.get(0).getTeamId()).isEqualTo(TEAM_ID);
      assertThat(list.get(0).getDependsOnTitle()).isEqualTo("集成-B");
    }
  }

  @Nested
  @DisplayName("3. removeDependency")
  class RemoveDependency {

    @Test
    void admin_removesFromDb() {
      service.addDependency(ADMIN_ID, TEAM_ID, taskA, taskB);
      service.removeDependency(ADMIN_ID, TEAM_ID, taskA, taskB);
      assertThat(
              dependencyRepository.findByTeamIdAndTaskIdAndDependsOnTaskId(
                  TEAM_ID, taskA, taskB))
          .isEmpty();
    }
  }

  @Nested
  @DisplayName("4. blocksDone")
  class BlocksDone {

    @Test
    void blocksUntilPredecessorDone() {
      service.addDependency(ADMIN_ID, TEAM_ID, taskA, taskB);
      assertThrows(
          BusinessException.class, () -> service.requireAllPredecessorsDone(TEAM_ID, taskA));

      TeamTask pred = teamTaskRepository.findById(taskB).orElseThrow();
      pred.setStatus(TeamTask.Status.DONE);
      teamTaskRepository.save(pred);
      service.requireAllPredecessorsDone(TEAM_ID, taskA);
    }
  }

  @Nested
  @DisplayName("5. removeAllRelations")
  class RemoveAllRelations {

    @Test
    void clearsEdgesInTeam() {
      long taskC = teamTaskRepository.save(newTeamTask(TEAM_ID, "集成-C")).getId();
      service.addDependency(ADMIN_ID, TEAM_ID, taskA, taskB);
      service.addDependency(ADMIN_ID, TEAM_ID, taskC, taskA);

      DependencyImpactVO impact = service.removeAllRelations(TEAM_ID, taskA);

      assertThat(impact.getTotalRemoved()).isEqualTo(2);
      assertThat(dependencyRepository.findByTeamIdAndTaskId(TEAM_ID, taskA)).isEmpty();
    }
  }

  @Nested
  @DisplayName("task / dependsOnTask 同 team")
  class SameTeam {

    @Test
    void addDependency_dependsOnInOtherTeam_rejected() {
      long otherTask = teamTaskRepository.save(newTeamTask(OTHER_TEAM_ID, "他团队")).getId();

      BusinessException ex =
          assertThrows(
              BusinessException.class,
              () -> service.addDependency(ADMIN_ID, TEAM_ID, taskA, otherTask));
      assertEquals(ErrorCode.DEPENDENCY_NOT_SAME_SCOPE, ex.getCode());
    }

    @Test
    void cycleDetection_scopedToTeam_only() {
      long otherTeamTask = teamTaskRepository.save(newTeamTask(OTHER_TEAM_ID, "X")).getId();
      long otherTeamSucc = teamTaskRepository.save(newTeamTask(OTHER_TEAM_ID, "Y")).getId();
      TeamTaskDependency foreign = new TeamTaskDependency();
      foreign.setTeamId(OTHER_TEAM_ID);
      foreign.setTaskId(otherTeamSucc);
      foreign.setDependsOnTaskId(otherTeamTask);
      dependencyRepository.save(foreign);

      service.addDependency(ADMIN_ID, TEAM_ID, taskB, taskA);
      BusinessException ex =
          assertThrows(
              BusinessException.class,
              () -> service.addDependency(ADMIN_ID, TEAM_ID, taskA, taskB));
      assertEquals(ErrorCode.DEPENDENCY_CYCLE, ex.getCode());
    }
  }

  private void saveMember(long teamId, long userId, TeamRole role) {
    TeamMember m = new TeamMember();
    m.setTeamId(teamId);
    m.setUserId(userId);
    m.setRole(role);
    teamMemberRepository.save(m);
  }

  private static TeamTask newTeamTask(long teamId, String title) {
    TeamTask task = new TeamTask();
    task.setTeamId(teamId);
    task.setCreatorId(ADMIN_ID);
    task.setTitle(title);
    task.setStatus(TeamTask.Status.TODO);
    task.setPriority(TeamTask.Priority.MEDIUM);
    task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
    return task;
  }
}
