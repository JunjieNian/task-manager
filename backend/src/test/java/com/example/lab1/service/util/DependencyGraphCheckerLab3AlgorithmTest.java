package com.example.lab1.service.util;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * 对照 {@code docs/lab3_dev_plan.md} §9.1 环检测算法的专项测试。
 * <p>
 * 约定：有向边 {@code taskId → dependsOnTaskId} 表示「task 依赖 dependsOn」；
 * 拟添加边 {@code (A, B)}（即 A 依赖 B，边 A→B）写入前，仅对<strong>已有</strong>邻接表
 * 从 B 出发 DFS，若能到达 A 则判为成环。
 */
@DisplayName("Lab3 §9.1 环检测（taskId → dependsOnTaskId + DFS 从 B 到 A）")
class DependencyGraphCheckerLab3AlgorithmTest {

  private static final long A = 10L;
  private static final long B = 20L;
  private static final long C = 30L;

  @Nested
  @DisplayName("拟添加边 (A,B) 前不写入邻接表")
  class ProposedEdgeNotPersistedInAdjacency {

    @Test
    void whenExistingEdgeBdependsOnA_onlyBtoAInGraph_beforeProposingAdependsOnB() {
      Map<Long, List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
      DependencyGraphChecker.addEdge(adjacency, B, A);

      assertThat(adjacency).containsKey(B);
      assertThat(adjacency.get(B)).containsExactly(A);
      assertThat(adjacency.getOrDefault(A, List.of())).doesNotContain(B);
    }

    @Test
    void wouldCreateCycle_doesNotMutateAdjacency() {
      Map<Long, List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
      DependencyGraphChecker.addEdge(adjacency, B, A);

      Map<Long, List<Long>> snapshot = copyAdjacency(adjacency);
      assertTrue(DependencyGraphChecker.wouldCreateCycle(A, B, adjacency));
      assertThat(adjacency).isEqualTo(snapshot);
    }

    @Test
    void dfsFromB_reachesA_thenProposedAdependsOnB_isCycle() {
      Map<Long, List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
      DependencyGraphChecker.addEdge(adjacency, B, A);

      assertTrue(
          DependencyGraphChecker.wouldCreateCycle(A, B, adjacency),
          "已有 B→A，拟加 A→B 应成环");
    }

    @Test
    void noPathFromBtoA_proposedAdependsOnB_isNotCycle() {
      Map<Long, List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
      DependencyGraphChecker.addEdge(adjacency, A, B);

      assertFalse(
          DependencyGraphChecker.wouldCreateCycle(A, B, adjacency),
          "仅有 A→B，拟再加 A→B 为重复边场景；此测试仅验证无 B→…→A 路径时不因环检测误报");
    }
  }

  @Nested
  @DisplayName("经典 A↔B 与链式成环")
  class CyclePatterns {

    @Test
    void classicMutualDependency_BdependsOnA_thenProposeAdependsOnB() {
      Map<Long, List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
      DependencyGraphChecker.addEdge(adjacency, B, A);
      assertTrue(DependencyGraphChecker.wouldCreateCycle(A, B, adjacency));
    }

    @Test
    void chain_AdependsOnB_BdependsOnC_proposeCdependsOnA_closesCycle() {
      Map<Long, List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
      DependencyGraphChecker.addEdge(adjacency, A, B);
      DependencyGraphChecker.addEdge(adjacency, B, C);
      assertTrue(DependencyGraphChecker.wouldCreateCycle(C, A, adjacency));
    }

    @ParameterizedTest(name = "拟添加 ({0},{1}) 在图 {2} 上 expectedCycle={3}")
    @CsvSource({
      "10, 20, '20>10', true",
      "30, 10, '10>20,20>30', true",
      "40, 10, '10>20', false"
    })
    void parameterizedProposedEdge(long proposedTask, long proposedDependsOn, String graphSpec, boolean expectedCycle) {
      Map<Long, List<Long>> adjacency = parseGraphSpec(graphSpec);
      assertThat(DependencyGraphChecker.wouldCreateCycle(proposedTask, proposedDependsOn, adjacency))
          .isEqualTo(expectedCycle);
    }
  }

  /**
   * 解析 {@code "20>10,10>20"} 为边：左侧 taskId 依赖右侧 dependsOnTaskId（左→右）。
   */
  private static Map<Long, List<Long>> parseGraphSpec(String graphSpec) {
    Map<Long, List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
    if (graphSpec == null || graphSpec.isBlank()) {
      return adjacency;
    }
    for (String segment : graphSpec.split(",")) {
      String[] parts = segment.trim().split(">");
      long from = Long.parseLong(parts[0].trim());
      long to = Long.parseLong(parts[1].trim());
      DependencyGraphChecker.addEdge(adjacency, from, to);
    }
    return adjacency;
  }

  private static Map<Long, List<Long>> copyAdjacency(Map<Long, List<Long>> source) {
    Map<Long, List<Long>> copy = new HashMap<>();
    for (Map.Entry<Long, List<Long>> entry : source.entrySet()) {
      copy.put(entry.getKey(), new ArrayList<>(entry.getValue()));
    }
    return copy;
  }
}
