package com.example.lab1.service;

import com.example.lab1.dto.PageResult;
import com.example.lab1.dto.TaskRequest;
import com.example.lab1.dto.TaskVO;
import com.example.lab1.entity.Task;

/**
 * 个人任务业务接口，与 api.md §6 对应。
 */
public interface TaskService {

    /**
     * 分页查询当前用户的任务，支持可选筛选条件。
     *
     * @param userId   当前用户 ID
     * @param page     页码，从 1 开始
     * @param pageSize 每页条数，1~50
     * @param status   可选状态筛选
     * @param priority 可选优先级筛选
     * @param keyword  可选标题关键字
     * @return 分页结果
     */
    PageResult<TaskVO> listTasks(
            long userId,
            int page,
            int pageSize,
            Task.Status status,
            Task.Priority priority,
            String keyword);

    /**
     * 查询任务详情；不存在或非本人时抛出业务异常。
     */
    TaskVO getTask(long userId, long taskId);

    /**
     * 创建任务并返回新主键。
     */
    long createTask(long userId, TaskRequest request);

    /**
     * 更新任务；不存在或非本人时抛出业务异常。
     */
    void updateTask(long userId, long taskId, TaskRequest request);

    /**
     * 删除任务；不存在或非本人时抛出业务异常。
     */
    void deleteTask(long userId, long taskId);
}
