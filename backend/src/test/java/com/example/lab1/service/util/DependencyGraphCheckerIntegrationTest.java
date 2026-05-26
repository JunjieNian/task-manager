package com.example.lab1.service.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.example.lab1.entity.PersonalTaskDependency;
import com.example.lab1.entity.Task;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 在嵌入式 H2 上从 {@link PersonalTaskDependencyRepository} 加载边并构图，
 * 验证 {@link DependencyGraphChecker} 与持久化数据联动的环检测行为。
 */
@DataJpaTest
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
@DisplayName("DependencyGraphChecker 集成测试（H2 + JPA）")
class DependencyGraphCheckerIntegrationTest {

  private static final long USER_ID = 42L;

  @Autowired private TaskRepository taskRepository;
  @Autowired private PersonalTaskDependencyRepository dependencyRepository;

  private long taskA;
  private long taskB;
  private long taskC;

  @BeforeEach
  void seedTasks() {
    dependencyRepository.deleteAll();
    taskRepository.deleteAll();
    taskA = taskRepository.save(newTask("Task A")).getId();
    taskB = taskRepository.save(newTask("Task B")).getId();
    taskC = taskRepository.save(newTask("Task C")).getId();
  }

  @Test
  void loadAdjacencyFromDb_existingBdependsOnA_proposedAdependsOnB_detectsCycle() {
    saveDependency(taskB, taskA);

    Map<Long, List<Long>> adjacency = loadAdjacencyFromDatabase();

    assertTrue(
        DependencyGraphChecker.wouldCreateCycle(taskA, taskB, adjacency),
        "库中已有 B→A，拟加 A→B 应判环");
  }

  @Test
  void loadAdjacencyFromDb_chainInDb_proposedEdgeClosesCycle() {
    saveDependency(taskA, taskB);
    saveDependency(taskB, taskC);

    Map<Long, List<Long>> adjacency = loadAdjacencyFromDatabase();

    assertTrue(DependencyGraphChecker.wouldCreateCycle(taskC, taskA, adjacency));
  }

  @Test
  void loadAdjacencyFromDb_unrelatedTask_proposedEdge_noCycle() {
    saveDependency(taskA, taskB);

    Map<Long, List<Long>> adjacency = loadAdjacencyFromDatabase();

    assertFalse(DependencyGraphChecker.wouldCreateCycle(taskC, taskA, adjacency));
  }

  @Test
  void buildAdjacencyFromEdges_matchesManualAddEdge() {
    saveDependency(taskB, taskA);
    List<PersonalTaskDependency> stored = dependencyRepository.findAll();
    assertThat(stored).hasSize(1);

    Map<Long, List<Long>> fromHelper =
        DependencyGraphChecker.buildAdjacencyFromEdges(
            stored.stream().map(StoredDependencyEdge::from).toList());
    Map<Long, List<Long>> manual = DependencyGraphChecker.newAdjacency();
    DependencyGraphChecker.addEdge(manual, taskB, taskA);

    assertThat(fromHelper).isEqualTo(manual);
    assertTrue(DependencyGraphChecker.wouldCreateCycle(taskA, taskB, fromHelper));
  }

  private Map<Long, List<Long>> loadAdjacencyFromDatabase() {
    return DependencyGraphChecker.buildAdjacencyFromEdges(
        dependencyRepository.findAll().stream().map(StoredDependencyEdge::from).toList());
  }

  private void saveDependency(long taskId, long dependsOnTaskId) {
    PersonalTaskDependency edge = new PersonalTaskDependency();
    edge.setTaskId(taskId);
    edge.setDependsOnTaskId(dependsOnTaskId);
    dependencyRepository.save(edge);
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

  private record StoredDependencyEdge(long taskId, long dependsOnTaskId)
      implements DependencyGraphChecker.TaskDependencyEdge {

    private static StoredDependencyEdge from(PersonalTaskDependency entity) {
      return new StoredDependencyEdge(entity.getTaskId(), entity.getDependsOnTaskId());
    }
  }
}
