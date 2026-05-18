package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.entity.PersonalTaskDependency;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

/**
 * 红灯测试：依赖 {@link PersonalTaskDependencyServiceImpl#addDependency} 接入
 * {@link com.example.lab1.service.util.DependencyGraphChecker} 后应转绿。
 * <p>
 * 业务规则（lab3 §9.1）：库中已有 B 依赖 A（边 B→A），再添加 A 依赖 B 应抛 {@code DEPENDENCY_CYCLE}。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PersonalTaskDependencyService 环检测红灯测试")
class PersonalTaskDependencyServiceImplCycleRedLightTest {

  private static final long USER_ID = 1L;
  private static final long TASK_A = 10L;
  private static final long TASK_B = 20L;

  @Mock private PersonalTaskDependencyRepository dependencyRepository;
  @Mock private TaskRepository taskRepository;
  @InjectMocks private PersonalTaskDependencyServiceImpl service;

  @Test
  @Disabled("红灯：实现 addDependency 后启用（应抛 DEPENDENCY_CYCLE / 60306）")
  void addDependency_whenBAlreadyDependsOnA_rejectAdependsOnB_withDependencyCycle() {
    Task taskA = ownedTask(TASK_A);
    Task taskB = ownedTask(TASK_B);
    when(taskRepository.findByIdAndUserId(TASK_A, USER_ID)).thenReturn(Optional.of(taskA));
    when(taskRepository.findByIdAndUserId(TASK_B, USER_ID)).thenReturn(Optional.of(taskB));
    when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_B))
        .thenReturn(Optional.empty());

    PersonalTaskDependency existingBtoA = new PersonalTaskDependency();
    existingBtoA.setTaskId(TASK_B);
    existingBtoA.setDependsOnTaskId(TASK_A);
    when(dependencyRepository.findAll()).thenReturn(List.of(existingBtoA));

    BusinessException ex =
        assertThrows(
            BusinessException.class,
            () -> service.addDependency(USER_ID, TASK_A, TASK_B));

    assertEquals(ErrorCode.DEPENDENCY_CYCLE, ex.getCode());
  }

  private static Task ownedTask(long taskId) {
    Task task = new Task();
    task.setId(taskId);
    task.setUserId(USER_ID);
    task.setTitle("t");
    task.setStatus(Task.Status.TODO);
    task.setPriority(Task.Priority.MEDIUM);
    return task;
  }
}
