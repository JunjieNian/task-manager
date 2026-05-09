package com.example.lab1.controller;

import com.example.lab1.exception.GlobalExceptionHandler;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.TeamLifecycleService;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.servlet.MockMvc;

/**
 * {@link TeamLifecycleController} Web 层测试空壳（Lab3 init 阶段）。
 * <p>
 * 由 {@code feature/backend-team-lifecycle} 分支负责补全 MockMvc 用例：
 * <ul>
 *   <li>POST /leave：Member/Admin 200 / Owner 403（{@code OWNER_CANNOT_LEAVE}）</li>
 *   <li>POST /transfer-owner：Owner 200 / 非 Owner 403 / 目标非 Admin 400</li>
 *   <li>DELETE 团队：Owner 200 / 非 Owner 403 / 团队不存在 404</li>
 *   <li>参数校验：transfer 缺 newOwnerUserId 或非正数 → 400</li>
 * </ul>
 */
@WebMvcTest(controllers = TeamLifecycleController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(GlobalExceptionHandler.class)
class TeamLifecycleControllerWebTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private TeamLifecycleService teamLifecycleService;

    @MockBean
    private CurrentUserIdProvider currentUserIdProvider;

    @Test
    @Disabled("TODO: Lab3 - feature/backend-team-lifecycle")
    void placeholderForLifecycleEndpoints() {
        // 留待承接分支按 Javadoc 列表补全
    }
}
