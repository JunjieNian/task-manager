package com.example.lab1.service.impl;

import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TeamLifecycleService;
import com.example.lab1.service.TeamPermissionService;

import org.springframework.stereotype.Service;

/**
 * {@link TeamLifecycleService} 占位实现。
 * <p>
 * 由 {@code feature/backend-team-lifecycle} 分支负责落地：
 * leave / removeMember / transferOwner / dissolveTeam 四类操作，全部 {@code @Transactional}，
 * 写日志与 unassign 任务等副作用必须与主操作在同一事务内。
 */
@Service
public class TeamLifecycleServiceImpl implements TeamLifecycleService {

    private final TeamRepository teamRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final TeamTaskRepository teamTaskRepository;
    private final TeamPermissionService teamPermissionService;
    private final ActivityLogService activityLogService;

    public TeamLifecycleServiceImpl(
            TeamRepository teamRepository,
            TeamMemberRepository teamMemberRepository,
            TeamTaskRepository teamTaskRepository,
            TeamPermissionService teamPermissionService,
            ActivityLogService activityLogService) {
        this.teamRepository = teamRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.teamTaskRepository = teamTaskRepository;
        this.teamPermissionService = teamPermissionService;
        this.activityLogService = activityLogService;
    }

    @Override
    public void leaveTeam(long teamId, long userId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-team-lifecycle");
    }

    @Override
    public void removeMember(long teamId, long ownerId, long targetUserId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-team-lifecycle");
    }

    @Override
    public void transferOwner(long teamId, long currentOwnerId, long newOwnerUserId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-team-lifecycle");
    }

    @Override
    public void dissolveTeam(long teamId, long ownerId) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-team-lifecycle");
    }
}
