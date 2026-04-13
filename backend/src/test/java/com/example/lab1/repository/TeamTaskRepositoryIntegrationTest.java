package com.example.lab1.repository;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.lab1.entity.TeamTask;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.test.context.TestPropertySource;

/**
 * 在嵌入式 H2 上验证 {@link TeamTaskRepository} 查询语义，重点保证「任务 id + 团队 id」
 * 联合条件能阻断跨团队误用同一数字 id 的越权场景。
 */
@DataJpaTest
@TestPropertySource(locations = "classpath:application-integrationtest.properties")
class TeamTaskRepositoryIntegrationTest {

    private static final long CREATOR_ID = 1L;
    private static final LocalDateTime DUE =
            LocalDateTime.of(2026, 6, 15, 12, 0, 0);

    @Autowired
    private TeamTaskRepository teamTaskRepository;

    @Test
    void findByIdAndTeamId_returnsEmpty_whenTaskBelongsToAnotherTeam() {
        long teamAlpha = 100L;
        long teamBeta = 200L;
        TeamTask inAlpha = persistTask(teamAlpha, "Alpha 任务");
        persistTask(teamBeta, "Beta 任务");

        assertThat(teamTaskRepository.findByIdAndTeamId(inAlpha.getId(), teamBeta)).isEmpty();
        assertThat(teamTaskRepository.findByIdAndTeamId(inAlpha.getId(), teamAlpha))
                .isPresent()
                .get()
                .extracting(TeamTask::getTitle)
                .isEqualTo("Alpha 任务");
    }

    @Test
    void findByTeamId_returnsOnlyTasksForThatTeam() {
        persistTask(10L, "T10");
        persistTask(10L, "T10b");
        persistTask(20L, "T20");

        List<TeamTask> for10 = teamTaskRepository.findByTeamId(10L);
        assertThat(for10).hasSize(2);
        assertThat(for10).extracting(TeamTask::getTitle).containsExactlyInAnyOrder("T10", "T10b");

        assertThat(teamTaskRepository.findByTeamId(20L)).hasSize(1);
        assertThat(teamTaskRepository.findByTeamId(999L)).isEmpty();
    }

    @Test
    void findByTeamIdOrderByDueAtAscIdAsc_sortsByDueDateThenId() {
        long teamId = 1L;
        persistTaskWithDue(teamId, "晚", LocalDateTime.of(2026, 12, 1, 12, 0));
        persistTaskWithDue(teamId, "早", LocalDateTime.of(2026, 1, 1, 12, 0));
        persistTaskWithDue(teamId, "中", LocalDateTime.of(2026, 6, 1, 12, 0));

        List<TeamTask> sorted = teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(teamId);

        assertThat(sorted).extracting(TeamTask::getTitle).containsExactly("早", "中", "晚");
    }

    /**
     * E1：截止时间相同时按主键升序，保证稳定排序（与 api.md 约定一致）。
     */
    @Test
    void findByTeamIdOrderByDueAtAscIdAsc_sameDueAt_sortsByIdAscending() {
        long teamId = 42L;
        LocalDateTime sameDue = LocalDateTime.of(2026, 8, 1, 9, 0);
        TeamTask firstInserted = persistTaskWithDue(teamId, "先插入", sameDue);
        TeamTask secondInserted = persistTaskWithDue(teamId, "后插入", sameDue);

        List<TeamTask> sorted = teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(teamId);

        assertThat(sorted).hasSize(2);
        assertThat(firstInserted.getId()).isLessThan(secondInserted.getId());
        assertThat(sorted.get(0).getId()).isEqualTo(firstInserted.getId());
        assertThat(sorted.get(1).getId()).isEqualTo(secondInserted.getId());
        assertThat(sorted).extracting(TeamTask::getTitle).containsExactly("先插入", "后插入");
    }

    /** 与「我的任务」一致：按 assignee 查询且排序与团队列表约定相同。 */
    @Test
    void findByAssigneeIdOrderByDueAtAscIdAsc_returnsOnlyTasksForAssignee() {
        long assignee = 7L;
        long otherAssignee = 8L;
        persistTaskWithAssignee(100L, "A", assignee, LocalDateTime.of(2026, 3, 1, 12, 0));
        persistTaskWithAssignee(100L, "B", otherAssignee, LocalDateTime.of(2026, 2, 1, 12, 0));
        persistTaskWithAssignee(100L, "C", assignee, LocalDateTime.of(2026, 4, 1, 12, 0));

        List<TeamTask> mine = teamTaskRepository.findByAssigneeIdOrderByDueAtAscIdAsc(assignee);

        assertThat(mine).extracting(TeamTask::getTitle).containsExactly("A", "C");
    }

    /** 与团队列表相同：assignee 视图下截止相同则按 id 稳定排序。 */
    @Test
    void findByAssigneeIdOrderByDueAtAscIdAsc_sameDueAt_sortsByIdAscending() {
        long assignee = 11L;
        LocalDateTime sameDue = LocalDateTime.of(2026, 9, 1, 10, 0);
        TeamTask first = persistTaskWithAssignee(300L, "先", assignee, sameDue);
        TeamTask second = persistTaskWithAssignee(300L, "后", assignee, sameDue);

        List<TeamTask> list = teamTaskRepository.findByAssigneeIdOrderByDueAtAscIdAsc(assignee);

        assertThat(list).hasSize(2);
        assertThat(first.getId()).isLessThan(second.getId());
        assertThat(list.get(0).getId()).isEqualTo(first.getId());
        assertThat(list).extracting(TeamTask::getTitle).containsExactly("先", "后");
    }

    private TeamTask persistTask(long teamId, String title) {
        TeamTask t = new TeamTask();
        t.setTeamId(teamId);
        t.setCreatorId(CREATOR_ID);
        t.setAssigneeId(null);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(TeamTask.Status.TODO);
        t.setPriority(TeamTask.Priority.MEDIUM);
        t.setDueAt(DUE);
        return teamTaskRepository.save(t);
    }

    private TeamTask persistTaskWithDue(long teamId, String title, LocalDateTime dueAt) {
        TeamTask t = new TeamTask();
        t.setTeamId(teamId);
        t.setCreatorId(CREATOR_ID);
        t.setAssigneeId(null);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(TeamTask.Status.TODO);
        t.setPriority(TeamTask.Priority.MEDIUM);
        t.setDueAt(dueAt);
        return teamTaskRepository.save(t);
    }

    private TeamTask persistTaskWithAssignee(long teamId, String title, long assigneeId, LocalDateTime dueAt) {
        TeamTask t = new TeamTask();
        t.setTeamId(teamId);
        t.setCreatorId(CREATOR_ID);
        t.setAssigneeId(assigneeId);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(TeamTask.Status.TODO);
        t.setPriority(TeamTask.Priority.MEDIUM);
        t.setDueAt(dueAt);
        return teamTaskRepository.save(t);
    }
}
