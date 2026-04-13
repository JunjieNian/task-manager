package com.example.lab1.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamRole;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.impl.TeamTaskServiceImpl;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/** {@link TeamTaskServiceImpl} 单元测试（Mock 仓储与权限，不连库）。 */
@ExtendWith(MockitoExtension.class)
class TeamTaskServiceImplTest {

    private static final long USER_ID = 1L;
    private static final long TEAM_ID = 100L;
    private static final long TASK_ID = 50L;

    @Mock
    private TeamTaskRepository teamTaskRepository;

    @Mock
    private TeamPermissionService teamPermissionService;

    @InjectMocks
    private TeamTaskServiceImpl teamTaskService;

    @Test
    void listTasks_member_seesMappedVos() {
        TeamMember membership = new TeamMember();
        membership.setRole(TeamRole.MEMBER);
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(membership);

        TeamTask t1 = sampleTask(1L, "A");
        TeamTask t2 = sampleTask(2L, "B");
        when(teamTaskRepository.findByTeamId(TEAM_ID)).thenReturn(List.of(t1, t2));

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertEquals(2, list.size());
        assertEquals("A", list.get(0).getTitle());
        assertEquals("B", list.get(1).getTitle());
        verify(teamPermissionService).requireMembership(TEAM_ID, USER_ID);
        verify(teamTaskRepository).findByTeamId(TEAM_ID);
    }

    @Test
    void listTasks_noTasks_returnsEmptyList() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        when(teamTaskRepository.findByTeamId(TEAM_ID)).thenReturn(List.of());

        List<TeamTaskVO> list = teamTaskService.listTasks(USER_ID, TEAM_ID);

        assertTrue(list.isEmpty());
    }

    @Test
    void listTasks_notMember_doesNotQueryTasks() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.listTasks(USER_ID, TEAM_ID));

        verify(teamTaskRepository, never()).findByTeamId(anyLong());
    }

    @Test
    void getTask_member_returnsVo() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        TeamTask task = sampleTask(TASK_ID, "详情");
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.of(task));

        TeamTaskVO vo = teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID);

        assertEquals(TASK_ID, vo.getId());
        assertEquals("详情", vo.getTitle());
        verify(teamTaskRepository).findByIdAndTeamId(TASK_ID, TEAM_ID);
    }

    @Test
    void getTask_notFound_throwsTeamTaskNotFound() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID)).thenReturn(new TeamMember());
        when(teamTaskRepository.findByIdAndTeamId(TASK_ID, TEAM_ID)).thenReturn(Optional.empty());

        BusinessException ex =
                assertThrows(
                        BusinessException.class,
                        () -> teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID));

        assertEquals(ErrorCode.TEAM_TASK_NOT_FOUND, ex.getCode());
        assertEquals("团队任务不存在", ex.getMessage());
    }

    @Test
    void getTask_notMember_doesNotQueryTask() {
        when(teamPermissionService.requireMembership(TEAM_ID, USER_ID))
                .thenThrow(new BusinessException(ErrorCode.NOT_TEAM_MEMBER, "您不是该团队成员"));

        assertThrows(
                BusinessException.class,
                () -> teamTaskService.getTask(USER_ID, TEAM_ID, TASK_ID));

        verify(teamTaskRepository, never()).findByIdAndTeamId(anyLong(), anyLong());
    }

    private static TeamTask sampleTask(long id, String title) {
        TeamTask t = new TeamTask();
        t.setId(id);
        t.setTeamId(TEAM_ID);
        t.setCreatorId(USER_ID);
        t.setTitle(title);
        t.setDescription(null);
        t.setStatus(TeamTask.Status.TODO);
        t.setPriority(TeamTask.Priority.MEDIUM);
        t.setDueAt(LocalDateTime.of(2026, 6, 1, 12, 0));
        t.setCreatedAt(LocalDateTime.of(2026, 5, 1, 10, 0));
        t.setUpdatedAt(LocalDateTime.of(2026, 5, 2, 10, 0));
        return t;
    }
}
