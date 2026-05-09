package com.example.lab1.service;

import com.example.lab1.repository.PersonalTaskDependencyRepository;
import com.example.lab1.repository.TaskRepository;
import com.example.lab1.service.impl.PersonalTaskDependencyServiceImpl;

import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

/**
 * {@link PersonalTaskDependencyServiceImpl} 单元测试空壳（Lab3 init 阶段）。
 * <p>
 * 由 {@code feature/backend-task-dependency} 分支负责补全：
 * <ul>
 *   <li>正常添加 / 列出 / 删除依赖</li>
 *   <li>自依赖（task_id == depends_on）应抛 {@code DEPENDENCY_CYCLE} 或参数错误</li>
 *   <li>环依赖（A→B 后再 B→A）应抛 {@code DEPENDENCY_CYCLE}</li>
 *   <li>跨用户的依赖应抛 {@code DEPENDENCY_NOT_SAME_SCOPE}</li>
 *   <li>removeDependency 不存在时抛 {@code DEPENDENCY_NOT_FOUND}</li>
 *   <li>requireAllPredecessorsDone：前置未 DONE 抛 {@code BLOCKED_BY_DEPENDENCY}</li>
 *   <li>removeAllRelations 返回正确的 {@code DependencyImpactVO} 计数</li>
 * </ul>
 */
@ExtendWith(MockitoExtension.class)
class PersonalTaskDependencyServiceImplTest {

    @Mock
    private PersonalTaskDependencyRepository dependencyRepository;

    @Mock
    private TaskRepository taskRepository;

    @InjectMocks
    private PersonalTaskDependencyServiceImpl personalTaskDependencyService;

    @Test
    @Disabled("TODO: Lab3 - feature/backend-task-dependency")
    void placeholderForCycleAndDoneRules() {
        // 留待承接分支按 Javadoc 列表补全
    }
}
