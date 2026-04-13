package com.example.lab1.service.impl;

import com.example.lab1.entity.TeamMember;
import com.example.lab1.service.TeamPermissionService;
import org.springframework.stereotype.Service;

/**
 * {@link TeamPermissionService} 实现。
 *
 * <p>TODO: Lab2 — 注入 TeamMemberRepository / TeamTaskRepository，实现四个校验方法。
 */
@Service
public class TeamPermissionServiceImpl implements TeamPermissionService {

    // TODO: 注入 TeamMemberRepository, TeamTaskRepository

    @Override
    public TeamMember requireMembership(long teamId, long userId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public TeamMember requireAdmin(long teamId, long userId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public TeamMember requireOwner(long teamId, long userId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }

    @Override
    public void requireTaskAssignee(long teamId, long taskId, long userId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }
}
