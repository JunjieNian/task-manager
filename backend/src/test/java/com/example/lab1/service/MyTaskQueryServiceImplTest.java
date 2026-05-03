package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.dto.MyTaskItemVO;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.impl.MyTaskQueryServiceImpl;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

/** {@link MyTaskQueryServiceImpl} 单元测试：Mock 仓储，不连库。 */
@ExtendWith(MockitoExtension.class)
class MyTaskQueryServiceImplTest {

    private static final long USER_ID = 42L;

    @Mock
    private TeamTaskRepository teamTaskRepository;

    @Mock
    private TeamRepository teamRepository;

    @InjectMocks
    private MyTaskQueryServiceImpl myTaskQueryService;

    @Test
    void listMyTasks_noAssignments_returnsEmptyList() {
        when(teamTaskRepository.findByAssigneeIdOrderByDueAtAscIdAsc(USER_ID)).thenReturn(List.of());

        List<MyTaskItemVO> list = myTaskQueryService.listMyTasks(USER_ID);

        assertTrue(list.isEmpty());
        verify(teamRepository, never()).findAllById(any());
    }

    @Test
    void listMyTasks_batchesTeamNamesAndMapsFields() {
        TeamTask t1 = sampleTask(1L, 100L, "任务甲");
        TeamTask t2 = sampleTask(2L, 200L, "任务乙");
        when(teamTaskRepository.findByAssigneeIdOrderByDueAtAscIdAsc(USER_ID)).thenReturn(List.of(t1, t2));

        Team teamA = new Team();
        teamA.setId(100L);
        teamA.setName("团队A");
        Team teamB = new Team();
        teamB.setId(200L);
        teamB.setName("团队B");
        when(teamRepository.findAllById(any())).thenReturn(List.of(teamA, teamB));

        List<MyTaskItemVO> list = myTaskQueryService.listMyTasks(USER_ID);

        assertEquals(2, list.size());
        assertEquals(1L, list.get(0).getTaskId());
        assertEquals(100L, list.get(0).getTeamId());
        assertEquals("团队A", list.get(0).getTeamName());
        assertEquals("任务甲", list.get(0).getTitle());
        assertEquals(2L, list.get(1).getTaskId());
        assertEquals("团队B", list.get(1).getTeamName());
    }

    @Test
    void listMyTasks_teamRowMissing_teamNameNull() {
        TeamTask t = sampleTask(9L, 999L, "孤儿团队引用");
        when(teamTaskRepository.findByAssigneeIdOrderByDueAtAscIdAsc(USER_ID)).thenReturn(List.of(t));
        when(teamRepository.findAllById(any())).thenReturn(List.of());

        List<MyTaskItemVO> list = myTaskQueryService.listMyTasks(USER_ID);

        assertEquals(1, list.size());
        assertNull(list.get(0).getTeamName());
    }

    private static TeamTask sampleTask(long id, long teamId, String title) {
        LocalDateTime due = LocalDateTime.of(2026, 6, 15, 12, 0, 0);
        TeamTask t = new TeamTask();
        t.setId(id);
        t.setTeamId(teamId);
        t.setCreatorId(1L);
        t.setAssigneeId(USER_ID);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(TeamTask.Status.TODO);
        t.setPriority(TeamTask.Priority.MEDIUM);
        t.setDueAt(due);
        t.setCreatedAt(LocalDateTime.of(2026, 5, 1, 10, 0));
        t.setUpdatedAt(LocalDateTime.of(2026, 5, 2, 10, 0));
        return t;
    }
}
