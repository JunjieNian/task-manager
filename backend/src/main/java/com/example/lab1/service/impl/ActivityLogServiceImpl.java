package com.example.lab1.service.impl;

import com.example.lab1.dto.TeamActivityVO;
import com.example.lab1.entity.TeamActivity;
import com.example.lab1.entity.User;
import com.example.lab1.repository.TeamActivityRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TeamPermissionService;

import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * {@link ActivityLogService} 的实现。
 * <p>
 * 负责写入团队活动日志与分页查询，actorName 由 {@link UserRepository} 批量补全，
 * 查询前会校验当前用户属于该团队。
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
        // 防御：action / targetType 不允许为空
        if (action == null || action.isBlank()) {
            throw new IllegalArgumentException("action must not be blank");
        }
        if (targetType == null || targetType.isBlank()) {
            throw new IllegalArgumentException("targetType must not be blank");
        }

        TeamActivity activity = new TeamActivity();
        activity.setTeamId(teamId);
        activity.setActorId(actorId);
        activity.setAction(action);
        activity.setTargetType(targetType);
        activity.setTargetId(targetId);
        activity.setPayloadJson(payloadJson);

        activityRepository.save(activity);
    }

    @Override
    public List<TeamActivityVO> listByTeam(long userId, long teamId, int limit, int offset) {
        // 1. 校验成员身份，不是成员抛异常（403）
        teamPermissionService.requireMembership(teamId, userId);

        // 2. 分页查询（PageRequest 页码从 0 开始，limit 为每页条数）
        int page = offset / limit;
        PageRequest pageable = PageRequest.of(page, limit);
        List<TeamActivity> activities =
                activityRepository.findByTeamIdOrderByCreatedAtDescIdDesc(teamId, pageable);

        // 3. 批量获取 actor 用户名，避免 N+1
        List<Long> actorIds = activities.stream()
                .map(TeamActivity::getActorId)
                .distinct()
                .toList();
        Map<Long, String> actorNameMap = actorIds.stream()
                .map(userRepository::findById)
                .filter(Optional::isPresent)
                .map(Optional::get)
                .collect(Collectors.toMap(User::getId, User::getUsername));

        // 4. 转换为 VO
        List<TeamActivityVO> vos = new ArrayList<>(activities.size());
        for (TeamActivity a : activities) {
            TeamActivityVO vo = new TeamActivityVO();
            vo.setId(a.getId());
            vo.setTeamId(a.getTeamId());
            vo.setActorId(a.getActorId());
            vo.setActorName(actorNameMap.getOrDefault(a.getActorId(), "Unknown"));
            vo.setAction(a.getAction());
            vo.setTargetType(a.getTargetType());
            vo.setTargetId(a.getTargetId());
            vo.setPayloadJson(a.getPayloadJson());
            vo.setCreatedAt(a.getCreatedAt());
            vos.add(vo);
        }

        return vos;
    }
}