package com.example.lab1.service.util;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 任务依赖有向图工具：在添加边 {@code taskId → dependsOnTaskId}（表示 task 依赖 dependsOn）前，
 * 用 DFS 判断是否会形成环。
 * <p>
 * 算法与 {@code docs/lab3_dev_plan.md} §9.1 一致：若从 {@code dependsOnTaskId} 出发能到达
 * {@code taskId}，则新增依赖将闭合环。
 */
public final class DependencyGraphChecker {

    private DependencyGraphChecker() {
    }

    /**
     * 判断在现有邻接表上再添加一条依赖边是否会形成环。
     *
     * @param taskId           后继任务（依赖方）
     * @param dependsOnTaskId  前置任务（被依赖方）
     * @param adjacency        邻接表：{@code adjacency.get(u)} 为 {@code u} 所依赖的全部前置任务 id
     * @return {@code true} 表示添加该边会产生环（含 {@code taskId == dependsOnTaskId} 的自依赖）
     */
    public static boolean wouldCreateCycle(
            long taskId, long dependsOnTaskId, Map<Long, ? extends Collection<Long>> adjacency) {
        if (taskId == dependsOnTaskId) {
            return true;
        }
        return canReach(dependsOnTaskId, taskId, adjacency);
    }

    /**
     * 构造可变邻接表，供 Service 从持久化边逐条填充。
     */
    public static Map<Long, List<Long>> newAdjacency() {
        return new HashMap<>();
    }

    /**
     * 向邻接表加入一条依赖边 {@code taskId → dependsOnTaskId}。
     */
    public static void addEdge(Map<Long, List<Long>> adjacency, long taskId, long dependsOnTaskId) {
        adjacency.computeIfAbsent(taskId, ignored -> new ArrayList<>()).add(dependsOnTaskId);
    }

    /**
     * 从已持久化的依赖边构建邻接表（每条边 {@code taskId → dependsOnTaskId}）。
     * <p>
     * 供 Service / 集成测试在调用 {@link #wouldCreateCycle} 前加载全图；拟添加的边不应写入此表。
     */
    public static Map<Long, List<Long>> buildAdjacencyFromEdges(
            Iterable<? extends TaskDependencyEdge> edges) {
        Map<Long, List<Long>> adjacency = newAdjacency();
        for (TaskDependencyEdge edge : edges) {
            addEdge(adjacency, edge.taskId(), edge.dependsOnTaskId());
        }
        return adjacency;
    }

    /** 依赖边只读视图，用于构图时与 JPA 实体解耦。 */
    public interface TaskDependencyEdge {
        long taskId();

        long dependsOnTaskId();
    }

    private static boolean canReach(
            long start, long target, Map<Long, ? extends Collection<Long>> adjacency) {
        if (start == target) {
            return true;
        }
        Set<Long> visited = new HashSet<>();
        Deque<Long> stack = new ArrayDeque<>();
        stack.push(start);
        while (!stack.isEmpty()) {
            long node = stack.pop();
            if (!visited.add(node)) {
                continue;
            }
            if (node == target) {
                return true;
            }
            Collection<Long> predecessors = adjacency.get(node);
            if (predecessors == null) {
                continue;
            }
            for (Long next : predecessors) {
                if (!visited.contains(next)) {
                    stack.push(next);
                }
            }
        }
        return false;
    }
}
