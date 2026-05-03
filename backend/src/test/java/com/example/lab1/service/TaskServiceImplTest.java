package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.PageResult;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.dto.TaskVO;
import com.example.lab1.entity.Task;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.service.impl.TaskServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * {@link TaskServiceImpl} 分页校验与仓储交互（Mock，不连库）。
 * <p>
 * 关键字检索（顺序子序列 LIKE）与列表排序规则见 {@link com.example.lab1.repository.TaskSpecificationsTest} 与
 * {@link com.example.lab1.repository.TaskSpecificationsIntegrationTest}。
 */
@ExtendWith(MockitoExtension.class)
class TaskServiceImplTest {

    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private TaskServiceImpl taskService;

    @Test
    void listTasks_rejectsPageZero() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> taskService.listTasks(1L, 0, 10, null, null, null));
        assertEquals(ErrorCode.PARAM_ERROR, ex.getCode());
    }

    @Test
    void listTasks_rejectsPageSizeTooLarge() {
        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> taskService.listTasks(1L, 1, 51, null, null, null));
        assertEquals(ErrorCode.PARAM_ERROR, ex.getCode());
    }

    @Test
    void listTasks_usesZeroBasedPageRequest() {
        Task entity = new Task();
        entity.setId(1L);
        entity.setUserId(1L);
        entity.setTitle("x");
        entity.setStatus(Task.Status.TODO);
        entity.setPriority(Task.Priority.LOW);
        entity.setDueAt(LocalDateTime.now());
        entity.setCreatedAt(LocalDateTime.now());
        entity.setUpdatedAt(LocalDateTime.now());

        when(taskRepository.findAll(any(Specification.class), any(Pageable.class)))
                .thenAnswer(
                        inv -> {
                            Pageable p = inv.getArgument(1);
                            assertEquals(0, p.getPageNumber());
                            assertEquals(10, p.getPageSize());
                            return new PageImpl<>(List.of(entity), p, 1);
                        });

        PageResult<TaskVO> result = taskService.listTasks(1L, 1, 10, null, null, null);
        assertEquals(1, result.getList().size());
        assertEquals(1, result.getTotal());
        assertEquals(1, result.getPage());
        assertEquals(10, result.getPageSize());
    }

    @Test
    void getTask_notFound_throws40400() {
        when(taskRepository.findByIdAndUserId(9L, 1L)).thenReturn(Optional.empty());
        BusinessException ex =
                assertThrows(BusinessException.class, () -> taskService.getTask(1L, 9L));
        assertEquals(ErrorCode.NOT_FOUND, ex.getCode());
        assertEquals("任务不存在", ex.getMessage());
    }

    @Test
    void createTask_setsUserIdAndSaves() {
        when(taskRepository.save(any(Task.class)))
                .thenAnswer(
                        inv -> {
                            Task t = inv.getArgument(0);
                            t.setId(100L);
                            return t;
                        });

        TaskRequest req = new TaskRequest();
        req.setTitle("  hello  ");
        req.setDescription("d");
        req.setStatus(Task.Status.DONE);
        req.setPriority(Task.Priority.HIGH);
        req.setDueAt(LocalDateTime.of(2026, 4, 1, 12, 0));

        long id = taskService.createTask(42L, req);
        assertEquals(100L, id);

        ArgumentCaptor<Task> cap = ArgumentCaptor.forClass(Task.class);
        verify(taskRepository).save(cap.capture());
        Task saved = cap.getValue();
        assertEquals(42L, saved.getUserId());
        assertEquals("hello", saved.getTitle());
        assertEquals(Task.Status.DONE, saved.getStatus());
    }
}
