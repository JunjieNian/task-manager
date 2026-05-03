package com.example.lab1.repository;

import com.example.lab1.entity.Task;

import org.springframework.data.jpa.domain.Specification;

import java.util.Optional;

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
     * 将关键字转为 LIKE 模式：字符按顺序出现、中间可隔字（如“数分”→“%数%分%”可命中“数学分析”）；
     * {@code %}、{@code _} 已转义；空白或仅空白则返回 empty。
     */
    static Optional<String> titleSubsequenceLikePattern(String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return Optional.empty();
        }
        String trimmed = keyword.trim();
        StringBuilder pattern = new StringBuilder();
        pattern.append('%');
        for (int i = 0; i < trimmed.length(); i++) {
            char ch = trimmed.charAt(i);
            if (Character.isWhitespace(ch)) {
                continue;
            }
            if (ch == '\\' || ch == '%' || ch == '_') {
                pattern.append('\\');
            }
            pattern.append(ch).append('%');
        }
        if (pattern.length() == 1) {
            return Optional.empty();
        }
        return Optional.of(pattern.toString());
    }

    /**
     * 标题关键字模糊匹配，{@code %}、{@code _} 已转义；空白关键字不产生过滤条件。
     */
    public static Specification<Task> titleContainsKeyword(String keyword) {
        return (root, query, cb) -> {
            Optional<String> patternOpt = titleSubsequenceLikePattern(keyword);
            if (patternOpt.isEmpty()) {
                return cb.conjunction();
            }
            return cb.like(root.get("title"), patternOpt.get(), '\\');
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

    /**
     * 任务列表排序策略：
     * <ol>
     *   <li>状态：IN_PROGRESS &gt; TODO &gt; DONE（已完成整体靠后）</li>
     *   <li>截止时间（dueAt）越早越靠前</li>
     *   <li>截止时间相同，优先级越高越靠前（HIGH &gt; MEDIUM &gt; LOW）</li>
     *   <li>优先级相同，更新时间越晚越靠前（updatedAt DESC）</li>
     * </ol>
     * <p>
     * 注意：状态与优先级均以字符串落库，不能依赖字母序排序，因此使用 {@code CASE WHEN} 映射为数值排序。
     */
    public static Specification<Task> orderByStatusDueAtPriorityUpdatedAt() {
        return (root, query, cb) -> {
            // 分页查询会派生出 count 查询（resultType=Long），count 查询不应带 orderBy
            if (query.getResultType() != Long.class && query.getResultType() != long.class) {
                var statusRank =
                        cb.selectCase(root.get("status"))
                                .when(Task.Status.IN_PROGRESS, 3)
                                .when(Task.Status.TODO, 2)
                                .when(Task.Status.DONE, 1)
                                .otherwise(0);

                var priorityRank =
                        cb.selectCase(root.get("priority"))
                                .when(Task.Priority.HIGH, 3)
                                .when(Task.Priority.MEDIUM, 2)
                                .when(Task.Priority.LOW, 1)
                                .otherwise(0);

                query.orderBy(
                        cb.desc(statusRank),
                        cb.asc(root.get("dueAt")),
                        cb.desc(priorityRank),
                        cb.desc(root.get("updatedAt")));
            }
            return cb.conjunction();
        };
    }
}
