package com.example.lab1.controller;

import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamTaskDependencyService;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@link TeamTaskDependencyController} Web 层测试空壳（Lab3 init 阶段）。
 * <p>
 * 由 {@code feature/backend-task-dependency} 分支负责补全 MockMvc 用例：
 * <ul>
 *   <li>GET 列依赖：成员 200 / 非成员 403</li>
 *   <li>POST 添加依赖：Admin 200 / Member 403 / 跨团队 400 / 环 400</li>
 *   <li>DELETE 依赖：Admin 200 / 不存在 404 / Member 403</li>
 *   <li>参数校验：dependsOnTaskId 为空或非正数 → 400</li>
 * </ul>
 */
@WebMvcTest(controllers = TeamTaskDependencyController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class TeamTaskDependencyControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TeamTaskDependencyService teamTaskDependencyService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    @Test
    @Disabled("TODO: Lab3 - feature/backend-task-dependency")
    void placeholderForDependencyEndpoints() {
        // 留待承接分支按 Javadoc 列表补全
    }
}
