package com.example.lab1.entity;

/**
 * 任务操作日志动作枚举，与 Lab4 日志表 {@code action} 列取值一致。
 */
public enum TaskLogAction {
    TASK_CREATED,
    TASK_UPDATED,
    TASK_STATUS_CHANGED,
    TASK_ASSIGNEE_CHANGED,
    TASK_DEPENDENCY_ADDED,
    TASK_DEPENDENCY_REMOVED,
    TASK_DELETED,
    TASK_UNASSIGNED_BY_MEMBER_LEAVE
}
