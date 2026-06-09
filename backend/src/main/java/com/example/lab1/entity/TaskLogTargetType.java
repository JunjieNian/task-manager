package com.example.lab1.entity;

/**
 * 任务操作日志目标对象类型枚举，与 Lab4 日志表 {@code target_type} 列取值一致。
 */
public enum TaskLogTargetType {
    PERSONAL_TASK,
    TEAM_TASK,
    TASK_ASSIGNEE,
    TASK_DEPENDENCY
}
