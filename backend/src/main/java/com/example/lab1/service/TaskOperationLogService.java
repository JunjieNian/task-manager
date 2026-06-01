package com.example.lab1.service;

import com.example.lab1.dto.TaskLogVO;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;

import java.util.List;

/**
 * Lab4 任务操作日志业务接口。
 * <p>
 * 由个人任务 / 团队任务 / 依赖 / 团队生命周期等写操作在事务中调用，
 * 同时为前端详情页提供日志查询能力。
 */
public interface TaskOperationLogService {

    /**
     * 记录一条个人任务操作日志。
     */
    void recordPersonalTaskAction(
            long ownerUserId,
            long actorId,
            long taskId,
            TaskLogAction action,
            TaskLogTargetType targetType,
            String taskTitleSnapshot,
            String summary,
            String detailJson);

    /**
     * 记录一条团队任务操作日志。
     */
    void recordTeamTaskAction(
            long teamId,
            long actorId,
            long taskId,
            TaskLogAction action,
            TaskLogTargetType targetType,
            String taskTitleSnapshot,
            String summary,
            String detailJson);

    /**
     * 查询个人任务日志；仅任务 owner 可读。
     */
    List<TaskLogVO> listPersonalTaskLogs(long userId, long taskId, int limit);

    /**
     * 查询团队任务日志；当前仍属于该团队且有权查看该任务的用户可读。
     */
    List<TaskLogVO> listTeamTaskLogs(long userId, long teamId, long taskId, int limit);
}
