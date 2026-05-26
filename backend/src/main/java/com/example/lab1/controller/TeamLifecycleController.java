package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.TransferOwnerRequest;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamLifecycleService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.io.Serializable;

/**
 * 团队生命周期接口（Lab3 新增）。
 *
 * <pre>
 * POST   /api/teams/{teamId}/leave            — 成员主动离开（Member/Admin）
 * POST   /api/teams/{teamId}/transfer-owner   — Owner 转让所有权
 * DELETE /api/teams/{teamId}                  — Owner 解散团队
 * </pre>
 *
 * <p>对应 {@code docs/api.md} §Lab3 团队生命周期。
 */
@RestController
@Validated
@RequestMapping("/api/teams/{teamId}")
public class TeamLifecycleController {

    private final TeamLifecycleService teamLifecycleService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamLifecycleController(
            TeamLifecycleService teamLifecycleService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.teamLifecycleService = teamLifecycleService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    @PostMapping("/leave")
    public Result<Serializable> leave(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId) {
        long userId = currentUserIdProvider.currentUserId();
        teamLifecycleService.leaveTeam(teamId, userId);
        return Result.successWithoutData("已离开团队");
    }

    @PostMapping("/transfer-owner")
    public Result<Serializable> transferOwner(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @Valid @RequestBody TransferOwnerRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        teamLifecycleService.transferOwner(teamId, userId, request.getNewOwnerUserId());
        return Result.successWithoutData("所有权转让成功");
    }

    @DeleteMapping
    public Result<Serializable> dissolve(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId) {
        long userId = currentUserIdProvider.currentUserId();
        teamLifecycleService.dissolveTeam(teamId, userId);
        return Result.successWithoutData("团队已解散");
    }
}
