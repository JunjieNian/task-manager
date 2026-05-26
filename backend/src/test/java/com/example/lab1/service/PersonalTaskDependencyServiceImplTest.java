package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.PersonalDependencyVO;
import com.example.lab1.entity.PersonalTaskDependency;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;

import org.springframework.dao.DataIntegrityViolationException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * {@link PersonalTaskDependencyServiceImpl} 单元测试（Mock 隔离，不连库）。
 * <p>
 * 五大功能分模块覆盖；环检测与越权深层场景见
 * {@link PersonalTaskDependencyServiceImplRobustnessRedLightTest} 与集成测试。
 */
@ExtendWith(MockitoExtension.class)
@DisplayName("PersonalTaskDependencyService 单元测试")
class PersonalTaskDependencyServiceImplTest {

    private static final long USER_ID = 1L;
    private static final long OTHER_USER_ID = 99L;
    private static final long TASK_A = 10L;
    private static final long TASK_B = 20L;
    private static final long TASK_C = 30L;

    @Mock private PersonalTaskDependencyRepository dependencyRepository;
    @Mock private TaskRepository taskRepository;
    @InjectMocks private PersonalTaskDependencyServiceImpl service;

    @Nested
    @DisplayName("1. addDependency")
    class AddDependency {

        @Test
        void success_persistsEdge() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            when(taskRepository.findByIdAndUserId(TASK_B, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_B)));
            when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_B))
                    .thenReturn(Optional.empty());
            when(dependencyRepository.findAll()).thenReturn(List.of());

            PersonalTaskDependency saved = new PersonalTaskDependency();
            saved.setId(100L);
            when(dependencyRepository.save(any(PersonalTaskDependency.class))).thenReturn(saved);

            long id = service.addDependency(USER_ID, TASK_A, TASK_B);

            assertEquals(100L, id);
            ArgumentCaptor<PersonalTaskDependency> captor =
                    ArgumentCaptor.forClass(PersonalTaskDependency.class);
            verify(dependencyRepository).save(captor.capture());
            assertEquals(TASK_A, captor.getValue().getTaskId());
            assertEquals(TASK_B, captor.getValue().getDependsOnTaskId());
        }

        @Test
        void selfDependency_throwsDependencyCycle() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_A))
                    .thenReturn(Optional.empty());
            when(dependencyRepository.findAll()).thenReturn(List.of());

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.addDependency(USER_ID, TASK_A, TASK_A));
            assertEquals(ErrorCode.DEPENDENCY_CYCLE, ex.getCode());
        }

        @Test
        void existingReverseEdge_throwsDependencyCycle() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            when(taskRepository.findByIdAndUserId(TASK_B, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_B)));
            when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_B))
                    .thenReturn(Optional.empty());

            PersonalTaskDependency bDependsOnA = new PersonalTaskDependency();
            bDependsOnA.setTaskId(TASK_B);
            bDependsOnA.setDependsOnTaskId(TASK_A);
            when(dependencyRepository.findAll()).thenReturn(List.of(bDependsOnA));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.addDependency(USER_ID, TASK_A, TASK_B));
            assertEquals(ErrorCode.DEPENDENCY_CYCLE, ex.getCode());
        }

        @Test
        void duplicateEdge_throwsConflict() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            when(taskRepository.findByIdAndUserId(TASK_B, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_B)));
            when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_B))
                    .thenReturn(Optional.of(new PersonalTaskDependency()));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.addDependency(USER_ID, TASK_A, TASK_B));
            assertEquals(ErrorCode.CONFLICT, ex.getCode());
        }

        @Test
        void otherUsersTask_throwsNotSameScope() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            when(taskRepository.findByIdAndUserId(TASK_B, USER_ID)).thenReturn(Optional.empty());
            Task otherUserTask = ownedTask(TASK_B);
            otherUserTask.setUserId(OTHER_USER_ID);
            when(taskRepository.findById(TASK_B)).thenReturn(Optional.of(otherUserTask));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.addDependency(USER_ID, TASK_A, TASK_B));
            assertEquals(ErrorCode.DEPENDENCY_NOT_SAME_SCOPE, ex.getCode());
        }

        @Test
        void doneTask_cannotAddPendingPredecessor() {
            Task doneTask = ownedTask(TASK_A);
            doneTask.setStatus(Task.Status.DONE);
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(doneTask));
            when(taskRepository.findByIdAndUserId(TASK_B, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_B)));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.addDependency(USER_ID, TASK_A, TASK_B));
            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, ex.getCode());
        }

        @Test
        void duplicateInsertRace_translatesToConflict() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            Task donePredecessor = ownedTask(TASK_B);
            donePredecessor.setStatus(Task.Status.DONE);
            when(taskRepository.findByIdAndUserId(TASK_B, USER_ID))
                    .thenReturn(Optional.of(donePredecessor));
            when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_B))
                    .thenReturn(Optional.empty());
            when(dependencyRepository.findAll()).thenReturn(List.of());
            when(dependencyRepository.save(any(PersonalTaskDependency.class)))
                    .thenThrow(new DataIntegrityViolationException("duplicate"));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.addDependency(USER_ID, TASK_A, TASK_B));
            assertEquals(ErrorCode.CONFLICT, ex.getCode());
        }
    }

    @Nested
    @DisplayName("2. listDependencies")
    class ListDependencies {

        @Test
        void returnsPredecessorMetadata() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));

            PersonalTaskDependency edge = new PersonalTaskDependency();
            edge.setId(1L);
            edge.setTaskId(TASK_A);
            edge.setDependsOnTaskId(TASK_B);
            edge.setCreatedAt(LocalDateTime.of(2026, 5, 1, 12, 0, 0));
            when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of(edge));

            Task predecessor = ownedTask(TASK_B);
            predecessor.setTitle("前置任务");
            predecessor.setStatus(Task.Status.IN_PROGRESS);
            when(taskRepository.findByIdAndUserId(TASK_B, USER_ID))
                    .thenReturn(Optional.of(predecessor));

            List<PersonalDependencyVO> list = service.listDependencies(USER_ID, TASK_A);

            assertEquals(1, list.size());
            assertEquals("前置任务", list.get(0).getDependsOnTitle());
            assertEquals("IN_PROGRESS", list.get(0).getDependsOnStatus());
        }

        @Test
        void emptyList_whenNoEdges() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of());

            assertEquals(0, service.listDependencies(USER_ID, TASK_A).size());
        }
    }

    @Nested
    @DisplayName("3. removeDependency")
    class RemoveDependency {

        @Test
        void existing_deletes() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            PersonalTaskDependency edge = new PersonalTaskDependency();
            edge.setTaskId(TASK_A);
            edge.setDependsOnTaskId(TASK_B);
            when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_B))
                    .thenReturn(Optional.of(edge));

            service.removeDependency(USER_ID, TASK_A, TASK_B);

            verify(dependencyRepository).delete(edge);
        }

        @Test
        void missing_throwsNotFound() {
            when(taskRepository.findByIdAndUserId(TASK_A, USER_ID))
                    .thenReturn(Optional.of(ownedTask(TASK_A)));
            when(dependencyRepository.findByTaskIdAndDependsOnTaskId(TASK_A, TASK_B))
                    .thenReturn(Optional.empty());

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.removeDependency(USER_ID, TASK_A, TASK_B));
            assertEquals(ErrorCode.DEPENDENCY_NOT_FOUND, ex.getCode());
        }
    }

    @Nested
    @DisplayName("4. blocksDone — requireAllPredecessorsDone")
    class BlocksDone {

        @Test
        void pendingPredecessor_throwsBlocked() {
            PersonalTaskDependency edge = new PersonalTaskDependency();
            edge.setDependsOnTaskId(TASK_B);
            when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of(edge));

            Task todo = ownedTask(TASK_B);
            todo.setStatus(Task.Status.TODO);
            when(taskRepository.findById(TASK_B)).thenReturn(Optional.of(todo));

            BusinessException ex =
                    assertThrows(
                            BusinessException.class,
                            () -> service.requireAllPredecessorsDone(TASK_A));
            assertEquals(ErrorCode.BLOCKED_BY_DEPENDENCY, ex.getCode());
            assertEquals("还有 1 个前置任务未完成", ex.getMessage());
        }

        @Test
        void allDone_passes() {
            PersonalTaskDependency edge = new PersonalTaskDependency();
            edge.setDependsOnTaskId(TASK_B);
            when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of(edge));

            Task done = ownedTask(TASK_B);
            done.setStatus(Task.Status.DONE);
            when(taskRepository.findById(TASK_B)).thenReturn(Optional.of(done));

            service.requireAllPredecessorsDone(TASK_A);
        }
    }

    @Nested
    @DisplayName("5. removeAllRelations")
    class RemoveAllRelations {

        @Test
        void returnsImpactCountsAndDeletes() {
            PersonalTaskDependency asSuccessor = new PersonalTaskDependency();
            asSuccessor.setTaskId(TASK_A);
            asSuccessor.setDependsOnTaskId(TASK_B);
            PersonalTaskDependency asPredecessor = new PersonalTaskDependency();
            asPredecessor.setTaskId(TASK_C);
            asPredecessor.setDependsOnTaskId(TASK_A);

            when(dependencyRepository.findByTaskId(TASK_A)).thenReturn(List.of(asSuccessor));
            when(dependencyRepository.findByDependsOnTaskId(TASK_A))
                    .thenReturn(List.of(asPredecessor));

            DependencyImpactVO impact = service.removeAllRelations(TASK_A);

            assertEquals(1, impact.getRemovedAsSuccessor());
            assertEquals(1, impact.getRemovedAsPredecessor());
            assertEquals(2, impact.getTotalRemoved());
            verify(dependencyRepository).deleteAllRelationsByTaskId(TASK_A);
        }
    }

    private static Task ownedTask(long taskId) {
        Task task = new Task();
        task.setId(taskId);
        task.setUserId(USER_ID);
        task.setTitle("t");
        task.setStatus(Task.Status.TODO);
        task.setPriority(Task.Priority.MEDIUM);
        task.setDueAt(LocalDateTime.of(2026, 12, 31, 23, 59));
        return task;
    }
}
