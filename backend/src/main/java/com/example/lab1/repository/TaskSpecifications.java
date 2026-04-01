package com.example.lab1.repository;

import com.example.lab1.entity.Task;
import org.springframework.data.jpa.domain.Specification;

/**
 * 任务动态查询条件，用于 api.md §6.1 可选筛选参数的组合。
 */
public final class TaskSpecifications {

    private TaskSpecifications() {}

    public static Specification<Task> ownedByUser(Long userId) {
        return (root, query, cb) -> cb.equal(root.get("userId"), userId);
    }

    public static Specification<Task> statusEquals(Task.Status status) {
        return (root, query, cb) ->
                status == null ? cb.conjunction() : cb.equal(root.get("status"), status);
    }

    public static Specification<Task> priorityEquals(Task.Priority priority) {
        return (root, query, cb) ->
                priority == null ? cb.conjunction() : cb.equal(root.get("priority"), priority);
    }

    /**
     * 标题关键字模糊匹配，{@code %}、{@code _} 已转义；空白关键字不产生过滤条件。
     */
    public static Specification<Task> titleContainsKeyword(String keyword) {
        return (root, query, cb) -> {
            if (keyword == null || keyword.isBlank()) {
                return cb.conjunction();
            }
            String trimmed = keyword.trim();
            String escaped =
                    trimmed.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
            return cb.like(root.get("title"), "%" + escaped + "%", '\\');
        };
    }

    public static Specification<Task> buildListSpec(
            Long userId, Task.Status status, Task.Priority priority, String keyword) {
        return Specification.allOf(
                ownedByUser(userId),
                statusEquals(status),
                priorityEquals(priority),
                titleContainsKeyword(keyword));
    }
}
