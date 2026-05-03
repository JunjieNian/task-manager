package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.MyTaskItemVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.MyTaskQueryService;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;

/**
 * 「我的任务」聚合接口。
 *
 * <pre>
 * GET /api/my-tasks — 返回分配给当前用户的全部团队任务
 * </pre>
 */
@RestController
@RequestMapping("/api/my-tasks")
public class MyTaskController {

    private final MyTaskQueryService myTaskQueryService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public MyTaskController(MyTaskQueryService myTaskQueryService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.myTaskQueryService = myTaskQueryService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    /**
     * 返回当前登录用户作为负责人（{@code assignee_id}）的全部团队任务，跨团队聚合。
     *
     * @return 统一 {@link Result}，{@code data} 为 {@link MyTaskItemVO} 的 {@link java.util.ArrayList}；无任务时为空数组
     */
    @GetMapping
    public Result<ArrayList<MyTaskItemVO>> list() {
        long userId = currentUserIdProvider.currentUserId();
        return Result.success(new ArrayList<>(myTaskQueryService.listMyTasks(userId)));
    }
}
