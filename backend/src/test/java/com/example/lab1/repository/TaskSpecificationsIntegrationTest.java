package com.example.lab1.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.lab1.entity.Task;

import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.test.context.TestPropertySource;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 在嵌入式 H2 上验证 {@link TaskSpecifications} 与仓储组合后的检索、排序行为。
 * <p>
 * 配置见 {@code classpath:application-integrationtest.properties}：显式 H2 数据源并覆盖主工程中的
 * {@code spring.jpa.properties.hibernate.dialect}（MySQL），否则可能导致不在 H2 上执行 DDL、表不存在。
 * {@code @DataJpaTest} 默认按测试方法回滚事务，无需 {@code deleteAll()}。
 */
@DataJpaTest
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
class TaskSpecificationsIntegrationTest {

    private static final long USER_ID = 1L;

    @Autowired
    private TaskRepository taskRepository;

    @PersistenceContext
    private EntityManager entityManager;

    @Test
    void listSpec_keywordSubsequence_matchesTitleInOrder() {
        taskRepository.save(
                newTask("数学分析", Task.Status.TODO, Task.Priority.LOW, LocalDateTime.of(2026, 6, 1, 12, 0)));

        Specification<Task> spec =
                TaskSpecifications.buildListSpec(USER_ID, null, null, "数分")
                        .and(TaskSpecifications.orderByStatusDueAtPriorityUpdatedAt());

        List<Task> list = taskRepository.findAll(spec, PageRequest.of(0, 10)).getContent();
        assertThat(list).hasSize(1);
        assertThat(list.get(0).getTitle()).isEqualTo("数学分析");
    }

    @Test
    void listSpec_order_statusInProgressThenTodoThenDone_thenDueAsc() {
        Task inProgEarly =
                newTask("A", Task.Status.IN_PROGRESS, Task.Priority.LOW, LocalDateTime.of(2026, 5, 1, 12, 0));
        Task inProgLate =
                newTask("B", Task.Status.IN_PROGRESS, Task.Priority.LOW, LocalDateTime.of(2026, 7, 1, 12, 0));
        LocalDateTime dueSame = LocalDateTime.of(2026, 6, 1, 12, 0);
        Task todo = newTask("C", Task.Status.TODO, Task.Priority.HIGH, dueSame);
        Task done = newTask("D", Task.Status.DONE, Task.Priority.HIGH, dueSame);
        taskRepository.saveAll(List.of(todo, done, inProgLate, inProgEarly));

        Specification<Task> spec =
                TaskSpecifications.buildListSpec(USER_ID, null, null, null)
                        .and(TaskSpecifications.orderByStatusDueAtPriorityUpdatedAt());

        List<Task> list = taskRepository.findAll(spec, PageRequest.of(0, 10)).getContent();
        assertThat(list).extracting(Task::getTitle).containsExactly("A", "B", "C", "D");
    }

    @Test
    void listSpec_sameStatusSameDue_priorityDesc() {
        LocalDateTime due = LocalDateTime.of(2026, 6, 1, 12, 0);
        Task low = newTask("lowPri", Task.Status.IN_PROGRESS, Task.Priority.LOW, due);
        Task high = newTask("highPri", Task.Status.IN_PROGRESS, Task.Priority.HIGH, due);
        taskRepository.save(high);
        taskRepository.save(low);

        Specification<Task> spec =
                TaskSpecifications.buildListSpec(USER_ID, null, null, null)
                        .and(TaskSpecifications.orderByStatusDueAtPriorityUpdatedAt());

        List<Task> list = taskRepository.findAll(spec, PageRequest.of(0, 10)).getContent();
        assertThat(list).extracting(Task::getTitle).containsExactly("highPri", "lowPri");
    }

    @Test
    void listSpec_sameStatusDuePriority_updatedAtDesc() {
        LocalDateTime due = LocalDateTime.of(2026, 6, 1, 12, 0);
        Task older = newTask("older", Task.Status.TODO, Task.Priority.MEDIUM, due);
        Task newer = newTask("newer", Task.Status.TODO, Task.Priority.MEDIUM, due);
        taskRepository.save(older);
        taskRepository.save(newer);
        entityManager.flush();

        Long idOlder = older.getId();
        Long idNewer = newer.getId();

        entityManager
                .createQuery("UPDATE Task t SET t.updatedAt = :u WHERE t.id = :id")
                .setParameter("u", LocalDateTime.of(2026, 1, 1, 10, 0))
                .setParameter("id", idOlder)
                .executeUpdate();
        entityManager
                .createQuery("UPDATE Task t SET t.updatedAt = :u WHERE t.id = :id")
                .setParameter("u", LocalDateTime.of(2026, 1, 2, 10, 0))
                .setParameter("id", idNewer)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        Specification<Task> spec =
                TaskSpecifications.buildListSpec(USER_ID, null, null, null)
                        .and(TaskSpecifications.orderByStatusDueAtPriorityUpdatedAt());

        List<Task> list = taskRepository.findAll(spec, PageRequest.of(0, 10)).getContent();
        assertThat(list).extracting(Task::getTitle).containsExactly("newer", "older");
    }

    private static Task newTask(String title, Task.Status status, Task.Priority priority, LocalDateTime due) {
        Task t = new Task();
        t.setUserId(USER_ID);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(status);
        t.setPriority(priority);
        t.setDueAt(due);
        return t;
    }
}
