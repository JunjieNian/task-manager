package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.AddTeamMemberRequest;
import com.example.lab1.dto.TeamCreateRequest;
import com.example.lab1.dto.TeamMemberVO;
import com.example.lab1.dto.TeamVO;
import com.example.lab1.dto.UpdateTeamMemberRoleRequest;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

/**
 * 团队与成员管理接口。
 *
 * <pre>
 * GET  /api/teams                                  — 当前用户团队列表
 * POST /api/teams                                  — 创建团队
 * GET  /api/teams/{teamId}                         — 团队详情
 * GET  /api/teams/{teamId}/members                 — 成员列表
 * POST /api/teams/{teamId}/members                 — 添加成员（Owner）
 * PUT  /api/teams/{teamId}/members/{userId}/role   — 修改成员角色（Owner）
 * </pre>
 */
@RestController
@RequestMapping("/api/teams")
public class TeamController {

    private final TeamService teamService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamController(TeamService teamService, CurrentUserIdProvider currentUserIdProvider) {
        this.teamService = teamService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    /** GET /api/teams */
    @GetMapping
    public Result<List<TeamVO>> list() {
        long userId = currentUserIdProvider.currentUserId();
        List<TeamVO> teams = teamService.listTeams(userId);
        return Result.success(teams);
    }

    /** POST /api/teams */
    @PostMapping
    public Result<Map<String, Long>> create(@Valid @RequestBody TeamCreateRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        long teamId = teamService.createTeam(userId, request);
        return Result.success(Map.of("teamId", teamId));
    }

    /** GET /api/teams/{teamId} */
    @GetMapping("/{teamId}")
    public Result<TeamVO> getById(@PathVariable long teamId) {
        long userId = currentUserIdProvider.currentUserId();
        TeamVO team = teamService.getTeam(userId, teamId);
        return Result.success(team);
    }

    /** GET /api/teams/{teamId}/members */
    @GetMapping("/{teamId}/members")
    public Result<List<TeamMemberVO>> listMembers(@PathVariable long teamId) {
        long userId = currentUserIdProvider.currentUserId();
        List<TeamMemberVO> members = teamService.listMembers(userId, teamId);
        return Result.success(members);
    }

    /** POST /api/teams/{teamId}/members */
    @PostMapping("/{teamId}/members")
    public Result<Void> addMember(
            @PathVariable long teamId,
            @Valid @RequestBody AddTeamMemberRequest request) {
        long userId = currentUserIdProvider.currentUserId();
        teamService.addMember(userId, teamId, request);
        return Result.success(null);
    }

    /** PUT /api/teams/{teamId}/members/{userId}/role */
    @PutMapping("/{teamId}/members/{userId}/role")
    public Result<Void> updateMemberRole(
            @PathVariable long teamId,
            @PathVariable long userId,
            @Valid @RequestBody UpdateTeamMemberRoleRequest request) {
        long currentUserId = currentUserIdProvider.currentUserId();
        teamService.updateMemberRole(currentUserId, teamId, userId, request);
        return Result.success(null);
    }
}