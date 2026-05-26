package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.TeamActivityVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;

import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;

/**
 * 团队活动日志接口（Lab3 新增）。
 *
 * <pre>
 * GET /api/teams/{teamId}/activities  — 拉取团队活动日志（成员可读，分页）
 * </pre>
 *
 * <p>对应 {@code docs/api.md} §Lab3 团队活动日志。
 */
@RestController
@Validated
@RequestMapping("/api/teams/{teamId}/activities")
public class TeamActivityController {

    /** 默认 / 最大每页数量；遵循 docs/lab3_dev_plan.md §3.5 */
    private static final int DEFAULT_LIMIT = 50;
    private static final int MAX_LIMIT = 200;

    private final ActivityLogService activityLogService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamActivityController(
            ActivityLogService activityLogService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.activityLogService = activityLogService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    @GetMapping
    public Result<ArrayList<TeamActivityVO>> list(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @RequestParam(defaultValue = "" + DEFAULT_LIMIT) int limit,
            @RequestParam(defaultValue = "0") int offset) {
        long userId = currentUserIdProvider.currentUserId();
        int safeLimit = Math.max(1, Math.min(limit, MAX_LIMIT));
        int safeOffset = Math.max(0, offset);
        return Result.success(new ArrayList<>(
                activityLogService.listByTeam(userId, teamId, safeLimit, safeOffset)));
    }
}
