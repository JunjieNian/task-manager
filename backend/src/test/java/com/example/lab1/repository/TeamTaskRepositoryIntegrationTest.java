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
}
