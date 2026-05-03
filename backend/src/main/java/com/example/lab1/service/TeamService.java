package com.example.lab1.service;

import com.example.lab1.dto.AddTeamMemberRequest;
import com.example.lab1.dto.TeamCreateRequest;
import com.example.lab1.dto.TeamMemberVO;
import com.example.lab1.dto.TeamVO;
import com.example.lab1.dto.UpdateTeamMemberRoleRequest;

import java.util.List;

/**
 * 团队管理业务接口，与 api.md §Lab2 团队基础 + 成员管理 对应。
 */
public interface TeamService {

    /**
     * 查询当前用户所在团队列表。
     */
    List<TeamVO> listTeams(long userId);

    /**
     * 创建团队，创建者自动成为 OWNER 并写入 team_members。
     *
     * @return 新团队 ID
     */
    long createTeam(long userId, TeamCreateRequest request);

    /**
     * 查询团队详情；非成员时抛业务异常。
     */
    TeamVO getTeam(long userId, long teamId);

    /**
     * 查询团队成员列表；非成员时抛业务异常。
     */
    List<TeamMemberVO> listMembers(long userId, long teamId);

    /**
     * 添加成员（Owner 专用）。
     */
    void addMember(long userId, long teamId, AddTeamMemberRequest request);

    /**
     * 修改成员角色（Owner 专用）。
     * <p>
     * 与「Member 修改任务状态」拆成两个独立入口，不走同一个更新接口。
     */
    void updateMemberRole(long userId, long teamId, long targetUserId, UpdateTeamMemberRoleRequest request);

    /**
     * 移除成员（Owner 专用，不能移除自己）。
     */
    void removeMember(long userId, long teamId, long targetUserId);
}
