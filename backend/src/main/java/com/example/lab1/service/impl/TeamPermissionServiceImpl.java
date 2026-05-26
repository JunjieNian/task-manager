  package com.example.lab1.service.impl;

  import com.example.lab1.common.ErrorCode;
  import com.example.lab1.entity.TeamMember;
  import com.example.lab1.entity.TeamRole;
  import com.example.lab1.entity.TeamTask;
  import com.example.lab1.exception.BusinessException;
  import com.example.lab1.repository.TeamMemberRepository;
  import com.example.lab1.repository.TeamRepository;
  import com.example.lab1.repository.TeamTaskRepository;
  import com.example.lab1.service.TeamPermissionService;

  import org.springframework.stereotype.Service;

  /**
   * {@link TeamPermissionService} 实现——集中进行团队成员与任务权限校验。
   *
   * <p>所有校验方法均采用"不满足即抛 {@link BusinessException}"的模式，
   * 成功时返回相关实体供调用方继续使用，避免重复查询数据库。</p>
   *
   * <ul>
   *   <li>{@link #requireMembership(long, long)}  —— 是否为团队成员</li>
   *   <li>{@link #requireAdmin(long, long)}       —— 是否为管理员或拥有者</li>
   *   <li>{@link #requireOwner(long, long)}       —— 是否为拥有者</li>
   *   <li>{@link #requireTaskAssignee(long, long, long)} —— 是否为任务负责人</li>
   * </ul>
   */
  @Service
  public class TeamPermissionServiceImpl implements TeamPermissionService {

      private final TeamRepository teamRepository;
      private final TeamMemberRepository teamMemberRepository;
      private final TeamTaskRepository teamTaskRepository;

      public TeamPermissionServiceImpl(
              TeamRepository teamRepository,
              TeamMemberRepository teamMemberRepository,
              TeamTaskRepository teamTaskRepository) {
          this.teamRepository = teamRepository;
          this.teamMemberRepository = teamMemberRepository;
          this.teamTaskRepository = teamTaskRepository;
      }

      /** {@inheritDoc} */
      @Override
      public TeamMember requireMembership(long teamId, long userId) {
          // 先检查团队是否存在，解散后应返回 404 而非 403
          if (!teamRepository.existsById(teamId)) {
              throw new BusinessException(ErrorCode.TEAM_NOT_FOUND, "团队不存在");
          }
          return teamMemberRepository.findByTeamIdAndUserId(teamId, userId)
                  .orElseThrow(() -> new BusinessException(
                          ErrorCode.NOT_TEAM_MEMBER,
                          "您不是该团队成员"));
      }

      /** {@inheritDoc} */
      @Override
      public TeamMember requireAdmin(long teamId, long userId) {
          TeamMember member = requireMembership(teamId, userId);
          if (member.getRole() != TeamRole.OWNER && member.getRole() != TeamRole.ADMIN) {
              throw new BusinessException(
                      ErrorCode.REQUIRE_ADMIN,
                      "需要管理员或拥有者权限");
          }
          return member;
      }

      /** {@inheritDoc} */
      @Override
      public TeamMember requireOwner(long teamId, long userId) {
          TeamMember member = requireMembership(teamId, userId);
          if (member.getRole() != TeamRole.OWNER) {
              throw new BusinessException(
                      ErrorCode.REQUIRE_OWNER,
                      "需要拥有者权限");
          }
          return member;
      }

      /** {@inheritDoc} */
      @Override
      public void requireTaskAssignee(long teamId, long taskId, long userId) {
          TeamTask task = teamTaskRepository.findByIdAndTeamId(taskId, teamId)
                  .orElseThrow(() -> new BusinessException(
                          ErrorCode.TEAM_TASK_NOT_FOUND,
                          "团队任务不存在"));
          if (task.getAssigneeId() == null || !task.getAssigneeId().equals(userId)) {
              throw new BusinessException(
                      ErrorCode.NOT_TASK_ASSIGNEE,
                      "任务未分配给您，无权修改状态");
          }
      }
  }