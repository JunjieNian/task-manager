package com.example.lab1.service;

import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;

import java.util.List;

/**
 * 团队任务业务接口，与 api.md §Lab2 团队任务 对应。
 * <p>
 * Admin/Owner 走完整的 create / update / delete 入口；
 * Member 只走 {@link #patchStatus} 入口，两者严格分开。
 */
public interface TeamTaskService {

    /**
     * 查询团队下全部任务；需是团队成员。
     */
    List<TeamTaskVO> listTasks(long userId, long teamId);

    /**
     * 查询团队任务详情；需是团队成员。
     */
    TeamTaskVO getTask(long userId, long teamId, long taskId);

    /**
     * 创建团队任务（Admin/Owner）。
     *
     * @return 新任务 ID
     */
    long createTask(long userId, long teamId, TeamTaskRequest request);

    /**
     * 完整更新团队任务字段（Admin/Owner）。
     */
    void updateTask(long userId, long teamId, long taskId, TeamTaskRequest request);

    /**
     * 仅更新任务状态（Member 更新分配给自己的任务）。
     * <p>
     * 与 {@link #updateTask} 是不同入口，不合并处理。
     */
    void patchStatus(long userId, long teamId, long taskId, UpdateTeamTaskStatusRequest request);

    /**
     * 删除团队任务（Admin/Owner）。
     */
    void deleteTask(long userId, long teamId, long taskId);
}
