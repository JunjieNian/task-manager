package com.example.lab1.service;

import com.example.lab1.dto.MyTaskItemVO;

import java.util.List;

/**
 * 「我的任务」聚合查询业务接口，对应 {@code GET /api/my-tasks}。
 * <p>
 * 汇总当前用户在所有团队中被分配的任务，提供统一的跨团队视图。
 */
public interface MyTaskQueryService {

    /**
     * 返回分配给当前用户的全部团队任务，每条附带来源团队名称。
     *
     * @param userId 当前用户主键
     * @return 任务列表，不会为 {@code null}
     */
    List<MyTaskItemVO> listMyTasks(long userId);
}
