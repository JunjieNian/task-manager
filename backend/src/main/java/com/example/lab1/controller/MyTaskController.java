package com.example.lab1.controller;

import com.example.lab1.common.Result;
import com.example.lab1.dto.MyTaskItemVO;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.MyTaskQueryService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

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

    /** GET /api/my-tasks */
    @GetMapping
    public Result<List<MyTaskItemVO>> list() {
        throw new UnsupportedOperationException("TODO: Lab2");
    }
}
