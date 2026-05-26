package com.example.lab1.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.PersonalDependencyVO;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;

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
 * {@link PersonalTaskDependencyServiceImpl} 集成测试：H2 + 真实 Repository + Service。
 */
@DataJpaTest
@Import(PersonalTaskDependencyServiceImpl.class)
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("PersonalTaskDependencyService 集成测试（H2）")
class PersonalTaskDependencyServiceImplIntegrationTest {

  private static final long USER_ID = 7L;

  @Autowired private PersonalTaskDependencyServiceImpl service;
  @Autowired private TaskRepository taskRepository;
  @Autowired private PersonalTaskDependencyRepository dependencyRepository;

  private long taskA;
  private long taskB;

  @BeforeEach
  void cleanAndSeed() {
    dependencyRepository.deleteAll();
    taskRepository.deleteAll();
    taskA = taskRepository.save(newTask("集成-A")).getId();
    taskB = taskRepository.save(newTask("集成-B")).getId();
  }

  @Nested
  @DisplayName("1. addDependency")
  class AddDependency {

    @Test
    void persistsEdge_readableByList() {
      long edgeId = service.addDependency(USER_ID, taskA, taskB);

      assertThat(edgeId).isPositive();
      assertThat(dependencyRepository.findByTaskIdAndDependsOnTaskId(taskA, taskB))
          .isPresent();
    }

    @Test
    void rejectsCycleWhenReverseEdgeExistsInDatabase() {
      service.addDependency(USER_ID, taskB, taskA);

      BusinessException ex =
          assertThrows(
              BusinessException.class, () -> service.addDependency(USER_ID, taskA, taskB));
      assertEquals(ErrorCode.DEPENDENCY_CYCLE, ex.getCode());
    }
  }

  @Nested
  @DisplayName("2. listDependencies")
  class ListDependencies {

    @Test
    void returnsSavedPredecessorWithTitleAndStatus() {
      service.addDependency(USER_ID, taskA, taskB);

      List<PersonalDependencyVO> list = service.listDependencies(USER_ID, taskA);

      assertThat(list).hasSize(1);
      assertThat(list.get(0).getDependsOnTaskId()).isEqualTo(taskB);
      assertThat(list.get(0).getDependsOnTitle()).isEqualTo("集成-B");
      assertThat(list.get(0).getDependsOnStatus()).isEqualTo("TODO");
    }

    @Test
    void emptyWhenNoDependencies() {
      assertThat(service.listDependencies(USER_ID, taskA)).isEmpty();
    }
  }

  @Nested
  @DisplayName("3. removeDependency")
  class RemoveDependency {

    @Test
    void removesEdgeFromDatabase() {
      service.addDependency(USER_ID, taskA, taskB);

      service.removeDependency(USER_ID, taskA, taskB);

      assertThat(dependencyRepository.findByTaskIdAndDependsOnTaskId(taskA, taskB))
          .isEmpty();
    }
  }

  @Nested
  @DisplayName("4. blocksDone — requireAllPredecessorsDone")
  class BlocksDone {

    @Test
    void blocksUntilPredecessorMarkedDone() {
      service.addDependency(USER_ID, taskA, taskB);

      assertThrows(
          BusinessException.class, () -> service.requireAllPredecessorsDone(taskA));

      Task predecessor = taskRepository.findById(taskB).orElseThrow();
      predecessor.setStatus(Task.Status.DONE);
      taskRepository.save(predecessor);

      service.requireAllPredecessorsDone(taskA);
    }
  }

  @Nested
  @DisplayName("5. removeAllRelations")
  class RemoveAllRelations {

    @Test
    void clearsBothDirectionsAndReturnsCounts() {
      long taskC = taskRepository.save(newTask("集成-C")).getId();
      service.addDependency(USER_ID, taskA, taskB);
      service.addDependency(USER_ID, taskC, taskA);

      DependencyImpactVO impact = service.removeAllRelations(taskA);

      assertThat(impact.getRemovedAsSuccessor()).isEqualTo(1);
      assertThat(impact.getRemovedAsPredecessor()).isEqualTo(1);
      assertThat(impact.getTotalRemoved()).isEqualTo(2);
      assertThat(dependencyRepository.findByTaskId(taskA)).isEmpty();
      assertThat(dependencyRepository.findByDependsOnTaskId(taskA)).isEmpty();
    }
  }

  private static Task newTask(String title) {
    Task task = new Task();
    task.setUserId(USER_ID);
    task.setTitle(title);
    task.setStatus(Task.Status.TODO);
    task.setPriority(Task.Priority.MEDIUM);
    task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59, 59));
    return task;
  }
}
