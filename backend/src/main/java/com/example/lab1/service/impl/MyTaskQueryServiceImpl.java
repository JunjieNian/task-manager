package com.example.lab1.service.impl;

import com.example.lab1.dto.MyTaskItemVO;
import com.example.lab1.entity.Team;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.MyTaskQueryService;

import org.springframework.stereotype.Service;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link MyTaskQueryService} 实现：按 {@code team_tasks.assignee_id} 聚合当前用户被指派的团队任务，
 * 与团队任务创建/更新时写入的 {@code assigneeId} 一致（见 {@code docs/api.md} §6.6.2 / §6.6.3）。
 */
@Service
public class MyTaskQueryServiceImpl implements MyTaskQueryService {

    private final TeamTaskRepository teamTaskRepository;
    private final TeamRepository teamRepository;

    public MyTaskQueryServiceImpl(TeamTaskRepository teamTaskRepository, TeamRepository teamRepository) {
        this.teamTaskRepository = teamTaskRepository;
        this.teamRepository = teamRepository;
    }

    @Override
    public List<MyTaskItemVO> listMyTasks(long userId) {
        List<TeamTask> tasks = teamTaskRepository.findByAssigneeIdOrderByDueAtAscIdAsc(userId);
        if (tasks.isEmpty()) {
            return List.of();
        }
        Set<Long> teamIds = new LinkedHashSet<>();
        for (TeamTask t : tasks) {
            teamIds.add(t.getTeamId());
        }
        Map<Long, String> teamIdToName =
                teamRepository.findAllById(teamIds).stream()
                        .collect(Collectors.toMap(Team::getId, Team::getName));
        return tasks.stream().map(t -> toVo(t, teamIdToName.get(t.getTeamId()))).toList();
    }

    private static MyTaskItemVO toVo(TeamTask task, String teamName) {
        MyTaskItemVO vo = new MyTaskItemVO();
        vo.setTaskId(task.getId());
        vo.setTeamId(task.getTeamId());
        vo.setTeamName(teamName);
        vo.setTitle(task.getTitle());
        vo.setStatus(task.getStatus());
        vo.setPriority(task.getPriority());
        vo.setDueAt(task.getDueAt());
        return vo;
    }
}
