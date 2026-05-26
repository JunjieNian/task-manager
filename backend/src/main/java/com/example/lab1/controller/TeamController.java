package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.AddTeamMemberRequest;
import com.example.lab1.dto.TeamCreateRequest;
import com.example.lab1.dto.TeamMemberVO;
import com.example.lab1.dto.TeamVO;
import com.example.lab1.dto.UpdateTeamMemberRoleRequest;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamLifecycleService;
import com.example.lab1.service.TeamService;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;

import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.*;

import java.io.Serializable;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 团队与成员管理接口。
 * ...（Javadoc 保持不变）
 */
@RestController
@Validated
@RequestMapping("/api/teams")
public class TeamController {

    private final TeamService teamService;
    private final TeamLifecycleService teamLifecycleService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamController(TeamService teamService,
                          TeamLifecycleService teamLifecycleService,
                          CurrentUserIdProvider currentUserIdProvider) {
        this.teamService = teamService;
        this.teamLifecycleService = teamLifecycleService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    /** GET /api/teams */
    @GetMapping
    public Result<ArrayList<TeamVO>> list() {
        long userId = currentUserIdProvider.currentUserId();
        List<TeamVO> teams = teamService.listTeams(userId);
        return Result.success(new ArrayList<>(teams));
    }

    /** POST /api/teams */
    @PostMapping
    public Result<LinkedHashMap<String, Long>> create(@Valid @RequestBody TeamCreateRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        long teamId = teamService.createTeam(userId, request);
        LinkedHashMap<String, Long> data = new LinkedHashMap<>();
        data.put("teamId", teamId);
        return Result.success(data);
    }

    /** GET /api/teams/{teamId} */
    @GetMapping("/{teamId}")
    public Result<TeamVO> getById(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId) {
        long userId = currentUserIdProvider.currentUserId();
        TeamVO team = teamService.getTeam(userId, teamId);
        return Result.success(team);
    }

    /** GET /api/teams/{teamId}/members */
    @GetMapping("/{teamId}/members")
    public Result<ArrayList<TeamMemberVO>> listMembers(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId) {
        long userId = currentUserIdProvider.currentUserId();
        List<TeamMemberVO> members = teamService.listMembers(userId, teamId);
        return Result.success(new ArrayList<>(members));
    }

    /** POST /api/teams/{teamId}/members */
    @PostMapping("/{teamId}/members")
    public Result<Serializable> addMember(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @Valid @RequestBody AddTeamMemberRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        teamService.addMember(userId, teamId, request);
        return Result.success(null);
    }

    /** PUT /api/teams/{teamId}/members/{userId}/role */
    @PutMapping("/{teamId}/members/{userId}/role")
    public Result<Serializable> updateMemberRole(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "用户 ID 必须为正整数") long userId,
            @Valid @RequestBody UpdateTeamMemberRoleRequest request) {
        long currentUserId = currentUserIdProvider.currentUserId();
        teamService.updateMemberRole(currentUserId, teamId, userId, request);
        return Result.success(null);
    }

    /** DELETE /api/teams/{teamId}/members/{userId} */
    @DeleteMapping("/{teamId}/members/{userId}")
    public Result<Serializable> removeMember(
            @PathVariable @Positive(message = "团队 ID 必须为正整数") long teamId,
            @PathVariable @Positive(message = "用户 ID 必须为正整数") long userId) {
        long currentUserId = currentUserIdProvider.currentUserId();
        // 委托给 TeamLifecycleService，统一处理 unassign + 日志
        teamLifecycleService.removeMember(teamId, currentUserId, userId);
        return Result.successWithoutData("成员已移除");
    }
}
