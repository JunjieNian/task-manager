package com.example.lab1.service.impl;

import com.example.lab1.dto.TeamActivityVO;
import com.example.lab1.repository.TeamActivityRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TeamPermissionService;

import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@link ActivityLogService} 占位实现。
 * <p>
 * 由 {@code feature/backend-team-lifecycle} 分支负责落地：record 写入与 listByTeam 查询，
 * actorName 由 {@link UserRepository} 批量补全。
 */
@Service
public class ActivityLogServiceImpl implements ActivityLogService {

    private final TeamActivityRepository activityRepository;
    private final UserRepository userRepository;
    private final TeamPermissionService teamPermissionService;

    public ActivityLogServiceImpl(
            TeamActivityRepository activityRepository,
            UserRepository userRepository,
            TeamPermissionService teamPermissionService) {
        this.activityRepository = activityRepository;
        this.userRepository = userRepository;
        this.teamPermissionService = teamPermissionService;
    }

    @Override
    public void record(long teamId, long actorId, String action,
                       String targetType, Long targetId, String payloadJson) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-team-lifecycle");
    }

    @Override
    public List<TeamActivityVO> listByTeam(long userId, long teamId, int limit, int offset) {
        throw new UnsupportedOperationException("TODO: Lab3 - feature/backend-team-lifecycle");
    }
}
