package com.example.lab1.service.impl;

import com.example.lab1.dto.MyTaskItemVO;
import com.example.lab1.service.MyTaskQueryService;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * {@link MyTaskQueryService} 实现。
 *
 * <p>TODO: Lab2 — 注入 TeamTaskRepository, TeamRepository，实现跨团队聚合查询。
 */
@Service
public class MyTaskQueryServiceImpl implements MyTaskQueryService {

    // TODO: 注入依赖

    @Override
    public List<MyTaskItemVO> listMyTasks(long userId) {
        throw new UnsupportedOperationException("TODO: Lab2");
    }
}
