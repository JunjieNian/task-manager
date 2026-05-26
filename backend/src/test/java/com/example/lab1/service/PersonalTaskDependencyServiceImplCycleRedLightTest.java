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

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

/**
 * 环检测专项红灯（已转绿）：lab3 §9.1 库中 B→A 后再加 A→B 须 {@code DEPENDENCY_CYCLE}。
 * <p>
 * 更多鲁棒性场景见 {@link PersonalTaskDependencyServiceImplRobustnessRedLightTest}。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PersonalTaskDependencyService 环检测专项（§9.1，已转绿）")
class PersonalTaskDependencyServiceImplCycleRedLightTest {

  private static final long USER_ID = 1L;
  private static final long TASK_A = 10L;
  private static final long TASK_B = 20L;

  @Mock private PersonalTaskDependencyRepository dependencyRepository;
  @Mock private TaskRepository taskRepository;
  @InjectMocks private PersonalTaskDependencyServiceImpl service;

  @Test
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
