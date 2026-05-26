package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.entity.PersonalTaskDependency;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;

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

/**
 * 个人任务依赖 Service 鲁棒性测试：边界输入、越权、数据不一致与环检测深层场景。
 * <p>
 * 无 {@link Disabled} 的用例应在当前实现下通过；带 {@link Disabled} 的为红灯，用于记录
 * 尚未要求或待产品决策的行为（启用前先改实现或删 {@link Disabled}）。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PersonalTaskDependencyService 鲁棒性 / 红灯测试")
class PersonalTaskDependencyServiceImplRobustnessRedLightTest {

  private static final long USER_ID = 1L;
  private static final long OTHER_USER = 99L;
  private static final long TASK_A = 10L;
  private static final long TASK_B = 20L;
  private static final long TASK_C = 30L;
  private static final long TASK_D = 40L;
  private static final long MISSING_ID = 9_999L;

  @Mock private PersonalTaskDependencyRepository dependencyRepository;
  @Mock private TaskRepository taskRepository;
  @InjectMocks private PersonalTaskDependencyServiceImpl service;

  @Nested
  @DisplayName("越权与缺失资源（应稳定失败，不应写库）")
  class AuthAndMissingResource {

    @Test
    void addDependency_successorTaskNotOwned_throwsNotFoundWithoutSave() {
      when(taskRepository.findByIdAndUserId(TASK_A, USER_ID)).thenReturn(Optional.empty());

      BusinessException ex =
          assertThrows(
              BusinessException.class, () -> service.addDependency(USER_ID, TASK_A, TASK_B));
      assertEquals(ErrorCode.NOT_FOUND, ex.getCode());
      verify(dependencyRepository, never()).save(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void addDependency_dependsOnTaskMissing_throwsNotFound() {
      when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
          .thenReturn(Optional.of(owned(TASK_A)));
      when(taskRepository.findByIdAndUserId(TASK_B, USER_ID)).thenReturn(Optional.empty());
      when(taskRepository.findById(TASK_B)).thenReturn(Optional.empty());

      assertEquals(
          ErrorCode.NOT_FOUND,
          assertThrows(
                  BusinessException.class,
                  () -> service.addDependency(USER_ID, TASK_A, TASK_B))
              .getCode());
    }

    @Test
    void listDependencies_taskNotOwned_throwsNotFound() {
      when(taskRepository.findByIdAndUserId(TASK_A, USER_ID)).thenReturn(Optional.empty());

      assertEquals(
          ErrorCode.NOT_FOUND,
          assertThrows(
                  BusinessException.class, () -> service.listDependencies(USER_ID, TASK_A))
              .getCode());
    }

    @Test
    void removeDependency_taskNotOwned_throwsNotFoundWithoutDelete() {
      when(taskRepository.findByIdAndUserId(TASK_A, USER_ID)).thenReturn(Optional.empty());

      assertThrows(
          BusinessException.class, () -> service.removeDependency(USER_ID, TASK_A, TASK_B));
      verify(dependencyRepository, never()).delete(org.mockito.ArgumentMatchers.any());
    }
  }

  @Nested
  @DisplayName("环检测深层场景")
  class CycleDetectionDepth {

    @Test
    void addDependency_chainDdependsOnPathToA_proposedAdependsOnD_throwsCycle() {
      when(taskRepository.findByIdAndUserId(TASK_A, USER_ID)).thenReturn(Optional.of(owned(TASK_A)));
      when(taskRepository.findByIdAndUserId(TASK_D, USER_ID)).thenReturn(Optional.of(owned(TASK_D)));
      when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_D))
          .thenReturn(Optional.empty());

      // 已有 D→C→B→A（D 依赖 C … 最终 B 依赖 A）；拟加 A→D 闭合环
      when(dependencyRepository.findAll())
          .thenReturn(List.of(edge(TASK_D, TASK_C), edge(TASK_C, TASK_B), edge(TASK_B, TASK_A)));

      assertEquals(
          ErrorCode.DEPENDENCY_CYCLE,
          assertThrows(
                  BusinessException.class,
                  () -> service.addDependency(USER_ID, TASK_A, TASK_D))
              .getCode());
    }
  }

  @Nested
  @DisplayName("blocksDone 边界")
  class BlocksDoneEdgeCases {

    @Test
    void requireAllPredecessorsDone_noEdges_passesSilently() {
      when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of());
      service.requireAllPredecessorsDone(TASK_A);
    }

    @Test
    void requireAllPredecessorsDone_twoPending_reportsCountTwo() {
      PersonalTaskDependency e1 = edge(TASK_A, TASK_B);
      PersonalTaskDependency e2 = edge(TASK_A, TASK_C);
      when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of(e1, e2));

      Task todoB = owned(TASK_B);
      Task todoC = owned(TASK_C);
      when(taskRepository.findById(TASK_B)).thenReturn(Optional.of(todoB));
      when(taskRepository.findById(TASK_C)).thenReturn(Optional.of(todoC));

      BusinessException ex =
          assertThrows(
              BusinessException.class, () -> service.requireAllPredecessorsDone(TASK_A));
      assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, ex.getCode());
      assertEquals("还有 2 个前置任务未完成", ex.getMessage());
    }

    @Test
    @Disabled(
        "红灯：前置任务已从 tasks 删除但依赖边仍在时，当前实现计为未完成；若产品要求改抛 NOT_FOUND 再启用")
    void requireAllPredecessorsDone_predecessorRowMissing_shouldDefineExplicitErrorCode() {
      PersonalTaskDependency edge = edge(TASK_A, MISSING_ID);
      when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of(edge));
      when(taskRepository.findById(MISSING_ID)).thenReturn(Optional.empty());

      BusinessException ex =
          assertThrows(
              BusinessException.class, () -> service.requireAllPredecessorsDone(TASK_A));
      assertEquals(ErrorCode.NOT_FOUND, ex.getCode());
    }
  }

  @Nested
  @DisplayName("removeAllRelations 边界")
  class RemoveAllRelationsEdgeCases {

    @Test
    void removeAllRelations_isolatedTask_returnsZeroCounts() {
      when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of());
      when(dependencyRepository.findByDependsOnTaskId(TASK_A)).thenReturn(List.of());

      DependencyImpactVO impact = service.removeAllRelations(TASK_A);

      assertEquals(0, impact.getTotalRemoved());
      verify(dependencyRepository).deleteAllRelationsByTaskId(TASK_A);
    }
  }

  @Nested
  @DisplayName("并发/一致性（红灯，待明确需求）")
  class ConcurrencyRedLight {

    @Test
    @Disabled("红灯：重复提交 addDependency 的竞态需 DB 唯一约束 + 捕获 DuplicateKey；当前仅靠先查后写")
    void addDependency_raceDuplicateInsert_shouldSurfaceConflictNot500() {
      // 启用前需集成 @DataJpaTest 或 Testcontainers 模拟并发
    }
  }

  private static Task owned(long id) {
    Task t = new Task();
    t.setId(id);
    t.setUserId(USER_ID);
    t.setTitle("t");
    t.setStatus(Task.Status.TODO);
    t.setPriority(Task.Priority.MEDIUM);
    return t;
  }

  private static PersonalTaskDependency edge(long taskId, long dependsOn) {
    PersonalTaskDependency e = new PersonalTaskDependency();
    e.setTaskId(taskId);
    e.setDependsOnTaskId(dependsOn);
    return e;
  }
}
