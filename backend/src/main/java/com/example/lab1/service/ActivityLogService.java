package com.example.lab1.service;

import com.example.lab1.dto.TeamActivityVO;

import java.util.List;

/**
 * 团队活动日志业务接口（Lab3 新增）。
 * <p>
 * 由各写操作 Service（团队任务 / 成员管理 / 依赖 / 生命周期）在事务中调用 {@link #record}
 * 写入；前端通过 {@link #listByTeam} 拉取。
 * 设计依据见 {@code docs/lab3_dev_plan.md} §3.5。
 */
public interface ActivityLogService {

    /**
     * 写一条活动日志。
     *
     * @param teamId      所属团队
     * @param actorId     操作发起人 user_id
     * @param action      动作语义 key（如 {@code TASK_CREATED}）
     * @param targetType  目标类型（如 {@code TEAM_TASK}）
     * @param targetId    目标 ID，可为 null
     * @param payloadJson 附加结构化负载，JSON 字符串，可为 null
     */
    void record(long teamId, long actorId, String action,
                String targetType, Long targetId, String payloadJson);

    /**
     * 拉取团队活动日志，按 {@code created_at DESC} 排序，分页。
     */
    List<TeamActivityVO> listByTeam(long userId, long teamId, int limit, int offset);
}
