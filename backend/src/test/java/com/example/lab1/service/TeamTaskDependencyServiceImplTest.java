package com.example.lab1.service;

import com.example.lab1.repository.TeamTaskDependencyRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.service.impl.TeamTaskDependencyServiceImpl;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link TeamTaskDependencyServiceImpl} 单元测试空壳（Lab3 init 阶段）。
 * <p>
 * 由 {@code feature/backend-task-dependency} 分支负责补全：
 * <ul>
 *   <li>Member 列依赖 / Admin 增删依赖正常路径</li>
 *   <li>Member 试图增删依赖 → {@code REQUIRE_ADMIN}</li>
 *   <li>非成员访问 → {@code NOT_TEAM_MEMBER}</li>
 *   <li>跨团队依赖（dependsOnTask 在另一 team）→ {@code DEPENDENCY_NOT_SAME_SCOPE}</li>
 *   <li>环依赖（DAG 检测）→ {@code DEPENDENCY_CYCLE}</li>
 *   <li>requireAllPredecessorsDone：前置未 DONE → {@code BLOCKED_BY_DEPENDENCY}</li>
 *   <li>removeAllRelations 在删除任务时被调用，返回正确计数 + 写活动日志</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class TeamTaskDependencyServiceImplTest {

    @Mock
    private TeamTaskDependencyRepository dependencyRepository;

    @Mock
    private TeamTaskRepository teamTaskRepository;

    @Mock
    private TeamPermissionService teamPermissionService;

    @Mock
    private ActivityLogService activityLogService;

    @InjectMocks
    private TeamTaskDependencyServiceImpl teamTaskDependencyService;

    @Test
    @Disabled("TODO: Lab3 - feature/backend-task-dependency")
    void placeholderForCycleScopeAndDoneRules() {
        // 留待承接分支按 Javadoc 列表补全
    }
}
