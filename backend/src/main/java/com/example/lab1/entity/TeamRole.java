package com.example.lab1.entity;

/**
 * 团队成员角色枚举，与 {@code team_members.role} 列取值一致。
 *
 * <ul>
 *   <li>{@link #OWNER}  — 创建者，最高权限</li>
 *   <li>{@link #ADMIN}  — 管理员，可管理任务与成员（除升降 Owner）</li>
 *   <li>{@link #MEMBER} — 普通成员，只能更新分配给自己的任务状态</li>
 * </ul>
 */
public enum TeamRole {
    OWNER,
    ADMIN,
    MEMBER
}
