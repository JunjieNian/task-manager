package com.example.lab1.service;

import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.impl.TeamLifecycleServiceImpl;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link TeamLifecycleServiceImpl} 单元测试空壳（Lab3 init 阶段）。
 * <p>
 * 由 {@code feature/backend-team-lifecycle} 分支负责补全：
 * <ul>
 *   <li>leaveTeam：Member/Admin 离队后任务 unassign + 写日志</li>
 *   <li>leaveTeam：Owner 走该入口 → {@code OWNER_CANNOT_LEAVE}</li>
 *   <li>removeMember：Owner 移除成员，等同 leave 副作用 + 角色校验</li>
 *   <li>transferOwner：成功转让，原 Owner 降 ADMIN，目标升 OWNER</li>
 *   <li>transferOwner：目标非 Admin → {@code TRANSFER_TARGET_NOT_ADMIN}</li>
 *   <li>transferOwner：自己转给自己 → 参数错误</li>
 *   <li>dissolveTeam：Owner 物理删团队，依赖 ON DELETE CASCADE</li>
 *   <li>dissolveTeam：非 Owner → {@code REQUIRE_OWNER}</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class TeamLifecycleServiceImplTest {

    @Mock
    private TeamRepository teamRepository;

    @Mock
    private TeamMemberRepository teamMemberRepository;

    @Mock
    private TeamTaskRepository teamTaskRepository;

    @Mock
    private TeamPermissionService teamPermissionService;

    @Mock
    private ActivityLogService activityLogService;

    @InjectMocks
    private TeamLifecycleServiceImpl teamLifecycleService;

    @Test
    @Disabled("TODO: Lab3 - feature/backend-team-lifecycle")
    void placeholderForLifecycleRules() {
        // 留待承接分支按 Javadoc 列表补全
    }
}
