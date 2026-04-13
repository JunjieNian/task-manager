package com.example.lab1.service;

import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link com.example.lab1.service.impl.TeamServiceImpl} 单元测试。
 *
 * <p>TODO: Lab2 — 参照 {@code TaskServiceImplTest} 的结构，
 * 注入 Mock 的 TeamRepository / TeamMemberRepository / TeamPermissionService，
 * 补充以下测试用例：
 * <ul>
 *   <li>createTeam_成功创建并自动写入OWNER成员记录</li>
 *   <li>addMember_非Owner时抛403</li>
 *   <li>addMember_已是成员时抛ALREADY_MEMBER</li>
 *   <li>updateMemberRole_Owner降级Admin为Member_成功</li>
 *   <li>getTeam_非成员时抛NOT_TEAM_MEMBER</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class TeamServiceImplTest {

    // TODO: @InjectMocks TeamServiceImpl teamService;
    // TODO: @Mock TeamRepository teamRepository;
    // TODO: @Mock TeamMemberRepository teamMemberRepository;
    // TODO: @Mock TeamPermissionService teamPermissionService;
}
