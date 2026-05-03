package com.example.lab1.controller;

/**
 * {@link TeamController} Web 层测试。
 *
 * <p>TODO: Lab2 — 参照 {@code TaskControllerWebTest} 的结构，
 * 使用 {@code @WebMvcTest(TeamController.class)} + {@code @MockBean TeamService}，
 * 补充以下测试用例：
 * <ul>
 *   <li>GET /api/teams — 200，返回团队列表</li>
 *   <li>POST /api/teams — 201，name 为空时 400</li>
 *   <li>POST /api/teams/{teamId}/members — 非 Owner 时 403</li>
 *   <li>PUT /api/teams/{teamId}/members/{userId}/role — role 为 null 时 400</li>
 * </ul>
 */
class TeamControllerWebTest {

    // TODO: @Autowired MockMvc mockMvc;
    // TODO: @MockBean TeamService teamService;
    // TODO: @MockBean CurrentUserIdProvider currentUserIdProvider;
}
