package com.example.lab1.service.impl;

import com.example.lab1.common.ErrorCode;
import com.example.lab1.dto.DependencyImpactVO;
import com.example.lab1.dto.TeamTaskRequest;
import com.example.lab1.dto.TeamTaskVO;
import com.example.lab1.dto.UpdateTeamTaskStatusRequest;
import com.example.lab1.entity.TaskLogAction;
import com.example.lab1.entity.TaskLogTargetType;
import com.example.lab1.entity.TeamMember;
import com.example.lab1.entity.TeamTask;
import com.example.lab1.entity.User;
import com.example.lab1.exception.BusinessException;
import com.example.lab1.repository.TeamMemberRepository;
import com.example.lab1.repository.TeamTaskRepository;
import com.example.lab1.repository.UserRepository;
import com.example.lab1.security.CurrentUserIdProvider;
import com.example.lab1.service.ActivityLogService;
import com.example.lab1.service.TaskOperationLogService;
import com.example.lab1.service.TeamPermissionService;
import com.example.lab1.service.TeamTaskDependencyService;
import com.example.lab1.service.TeamTaskService;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * {@link TeamTaskService} 实现。
 */
@Service
public class TeamTaskServiceImpl implements TeamTaskService {

    private static final String ACTION_TASK_DELETED = "TASK_DELETED";
    private static final String TARGET_TYPE_TEAM_TASK = "TEAM_TASK";

    private final TeamTaskRepository teamTaskRepository;
    private final TeamMemberRepository teamMemberRepository;
    private final UserRepository userRepository;
    private final TeamPermissionService teamPermissionService;
    private final TeamTaskDependencyService teamTaskDependencyService;
    private final ActivityLogService activityLogService;
    private final TaskOperationLogService taskOperationLogService;
    private final CurrentUserIdProvider currentUserIdProvider;

    public TeamTaskServiceImpl(
            TeamTaskRepository teamTaskRepository,
            TeamMemberRepository teamMemberRepository,
            UserRepository userRepository,
            TeamPermissionService teamPermissionService,
            TeamTaskDependencyService teamTaskDependencyService,
            ActivityLogService activityLogService,
            TaskOperationLogService taskOperationLogService,
            CurrentUserIdProvider currentUserIdProvider) {
        this.teamTaskRepository = teamTaskRepository;
        this.teamMemberRepository = teamMemberRepository;
        this.userRepository = userRepository;
        this.teamPermissionService = teamPermissionService;
        this.teamTaskDependencyService = teamTaskDependencyService;
        this.activityLogService = activityLogService;
        this.taskOperationLogService = taskOperationLogService;
        this.currentUserIdProvider = currentUserIdProvider;
    }

    @Override
    public List<TeamTaskVO> listTasks(long userId, long teamId) {
        teamPermissionService.requireMembership(teamId, userId);
        List<TeamTask> entities = teamTaskRepository.findByTeamIdOrderByDueAtAscIdAsc(teamId);
        Map<Long, String> idToUsername = loadIdToUsername(collectUserIds(entities));
        Set<Long> memberIds = loadTeamMemberIds(teamId);
        return entities.stream().map(e -> toVoWithUsernames(e, idToUsername, memberIds)).toList();
    }

    @Override
    public TeamTaskVO getTask(long userId, long teamId, long taskId) {
        teamPermissionService.requireMembership(teamId, userId);
        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        Map<Long, String> idToUsername = loadIdToUsername(collectUserIds(List.of(task)));
        return toVoWithUsernames(task, idToUsername, loadTeamMemberIds(teamId));
    }

    @Override
    @Transactional
    public long createTask(long userId, long teamId, TeamTaskRequest request) {
        teamPermissionService.requireAdmin(teamId, userId);
        requireAssigneeInTeamIfPresent(teamId, request.getAssigneeId());

        TeamTask entity = new TeamTask();
        entity.setTeamId(teamId);
        entity.setCreatorId(userId);
        entity.setAssigneeId(request.getAssigneeId());
        entity.setTitle(request.getTitle());
        entity.setDescription(request.getDescription());
        entity.setStatus(request.getStatus());
        entity.setPriority(request.getPriority());
        entity.setDueAt(request.getDueAt());
        teamTaskRepository.save(entity);

        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                entity.getId(),
                TaskLogAction.TASK_CREATED,
                TaskLogTargetType.TEAM_TASK,
                entity.getTitle(),
                "创建了任务",
                null);

        return entity.getId();
    }

    @Override
    @Transactional
    public void updateTask(long userId, long teamId, long taskId, TeamTaskRequest request) {
        teamPermissionService.requireAdmin(teamId, userId);

        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        if (request.getStatus() == TeamTask.Status.DONE) {
            teamTaskDependencyService.requireAllPredecessorsDone(teamId, taskId);
        }

        Long oldAssigneeId = task.getAssigneeId();
        // 计算最终指派对象，处理"已离队负责人"的保留 / 重启清空逻辑
        Long effectiveAssigneeId =
                resolveEffectiveAssignee(teamId, request, oldAssigneeId);

        BasicInfoSnapshot beforeBasicInfo = BasicInfoSnapshot.from(task);
        TeamTask.Status oldStatus = task.getStatus();
        task.setTitle(request.getTitle());
        task.setDescription(request.getDescription());
        task.setStatus(request.getStatus());
        task.setPriority(request.getPriority());
        task.setDueAt(request.getDueAt());
        task.setAssigneeId(effectiveAssigneeId);
        teamTaskRepository.save(task);
        recordBasicInfoUpdateLogIfNeeded(teamId, taskId, task, beforeBasicInfo);
        recordAssigneeChangeLogIfNeeded(teamId, taskId, task, oldAssigneeId);
        recordStatusChangeLogIfNeeded(teamId, taskId, task, oldStatus);
    }

    @Override
    @Transactional
    public void patchStatus(long userId, long teamId, long taskId,
            UpdateTeamTaskStatusRequest request) {
        teamPermissionService.requireMembership(teamId, userId);
        teamPermissionService.requireTaskAssignee(teamId, taskId, userId);
        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        if (request.getStatus() == TeamTask.Status.DONE) {
            teamTaskDependencyService.requireAllPredecessorsDone(teamId, taskId);
        }

        TeamTask.Status oldStatus = task.getStatus();
        task.setStatus(request.getStatus());
        teamTaskRepository.save(task);
        recordStatusChangeLogIfNeeded(teamId, taskId, task, oldStatus);
    }

    @Override
    @Transactional
    public void deleteTask(long userId, long teamId, long taskId) {
        teamPermissionService.requireAdmin(teamId, userId);
        TeamTask task =
                teamTaskRepository
                        .findByIdAndTeamId(taskId, teamId)
                        .orElseThrow(
                                () ->
                                        new BusinessException(
                                                ErrorCode.TEAM_TASK_NOT_FOUND, "团队任务不存在"));
        DependencyImpactVO impact = teamTaskDependencyService.removeAllRelations(teamId, taskId);
        recordDependencyCleanupOnTaskDelete(userId, teamId, taskId, impact);
        recordTeamTaskDeleteLog(teamId, taskId, task.getTitle());
        teamTaskRepository.delete(task);
    }

    private void recordTeamTaskDeleteLog(long teamId, long taskId, String taskTitle) {
        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                taskId,
                TaskLogAction.TASK_DELETED,
                TaskLogTargetType.TEAM_TASK,
                taskTitle,
                "删除了任务",
                null);
    }

    private void recordDependencyCleanupOnTaskDelete(
            long actorId, long teamId, long taskId, DependencyImpactVO impact) {
        if (impact.getTotalRemoved() <= 0) {
            return;
        }
        String payload =
                String.format(
                        "{\"removedAsSuccessor\":%d,\"removedAsPredecessor\":%d,\"totalRemoved\":%d}",
                        impact.getRemovedAsSuccessor(),
                        impact.getRemovedAsPredecessor(),
                        impact.getTotalRemoved());
        activityLogService.record(
                teamId, actorId, ACTION_TASK_DELETED, TARGET_TYPE_TEAM_TASK, taskId, payload);
    }

    private void recordStatusChangeLogIfNeeded(
            long teamId, long taskId, TeamTask task, TeamTask.Status oldStatus) {
        if (oldStatus == task.getStatus()) {
            return;
        }
        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                taskId,
                TaskLogAction.TASK_STATUS_CHANGED,
                TaskLogTargetType.TEAM_TASK,
                task.getTitle(),
                "将任务状态从 " + oldStatus + " 改为 " + task.getStatus(),
                "{\"oldStatus\":\""
                        + oldStatus
                        + "\",\"newStatus\":\""
                        + task.getStatus()
                        + "\"}");
    }

    private void recordBasicInfoUpdateLogIfNeeded(
            long teamId, long taskId, TeamTask task, BasicInfoSnapshot before) {
        List<FieldChange> changes = before.collectChanges(task);
        if (changes.isEmpty()) {
            return;
        }
        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                taskId,
                TaskLogAction.TASK_UPDATED,
                TaskLogTargetType.TEAM_TASK,
                task.getTitle(),
                buildBasicInfoUpdateSummary(changes),
                buildBasicInfoUpdateDetailJson(changes));
    }

    private void recordAssigneeChangeLogIfNeeded(
            long teamId, long taskId, TeamTask task, Long oldAssigneeId) {
        Long newAssigneeId = task.getAssigneeId();
        if (Objects.equals(oldAssigneeId, newAssigneeId)) {
            return;
        }
        String oldAssigneeName = resolveAssigneeDisplayName(oldAssigneeId);
        String newAssigneeName = resolveAssigneeDisplayName(newAssigneeId);
        taskOperationLogService.recordTeamTaskAction(
                teamId,
                currentUserIdProvider.currentUserId(),
                taskId,
                TaskLogAction.TASK_ASSIGNEE_CHANGED,
                TaskLogTargetType.TEAM_TASK,
                task.getTitle(),
                "将任务负责人从 " + oldAssigneeName + " 改为 " + newAssigneeName,
                buildAssigneeChangeDetailJson(
                        oldAssigneeId, newAssigneeId, oldAssigneeName, newAssigneeName));
    }

    private String resolveAssigneeDisplayName(Long assigneeId) {
        if (assigneeId == null) {
            return "未指派";
        }
        return userRepository
                .findById(assigneeId)
                .map(User::getUsername)
                .orElse("Unknown");
    }

    private static String buildAssigneeChangeDetailJson(
            Long oldAssigneeId,
            Long newAssigneeId,
            String oldAssigneeName,
            String newAssigneeName) {
        return "{\"oldAssigneeId\":"
                + jsonLongValue(oldAssigneeId)
                + ",\"newAssigneeId\":"
                + jsonLongValue(newAssigneeId)
                + ",\"oldAssigneeName\":"
                + jsonValue(oldAssigneeName)
                + ",\"newAssigneeName\":"
                + jsonValue(newAssigneeName)
                + "}";
    }

    private static String jsonLongValue(Long value) {
        return value == null ? "null" : value.toString();
    }

    private static String buildBasicInfoUpdateSummary(List<FieldChange> changes) {
        if (changes.size() == 1) {
            return "更新了任务" + changes.get(0).label();
        }
        String fields =
                changes.stream().map(FieldChange::label).collect(Collectors.joining("、"));
        return "更新了任务" + fields;
    }

    private static String buildBasicInfoUpdateDetailJson(List<FieldChange> changes) {
        StringBuilder json = new StringBuilder("{\"changes\":[");
        for (int i = 0; i < changes.size(); i++) {
            if (i > 0) {
                json.append(',');
            }
            FieldChange change = changes.get(i);
            json.append("{\"field\":")
                    .append(jsonString(change.fieldKey()))
                    .append(",\"oldValue\":")
                    .append(jsonValue(change.oldValue()))
                    .append(",\"newValue\":")
                    .append(jsonValue(change.newValue()))
                    .append('}');
        }
        json.append("]}");
        return json.toString();
    }

    private static String jsonString(String value) {
        return "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"").replace("\n", "\\n") + "\"";
    }

    private static String jsonValue(String value) {
        return value == null ? "null" : jsonString(value);
    }

    private record BasicInfoSnapshot(String title, String description, TeamTask.Priority priority, LocalDateTime dueAt) {

        static BasicInfoSnapshot from(TeamTask task) {
            return new BasicInfoSnapshot(
                    task.getTitle(), task.getDescription(), task.getPriority(), task.getDueAt());
        }

        List<FieldChange> collectChanges(TeamTask task) {
            List<FieldChange> changes = new ArrayList<>();
            if (!Objects.equals(title, task.getTitle())) {
                changes.add(new FieldChange("title", "标题", title, task.getTitle()));
            }
            if (!Objects.equals(description, task.getDescription())) {
                changes.add(
                        new FieldChange(
                                "description", "描述", description, task.getDescription()));
            }
            if (priority != task.getPriority()) {
                changes.add(
                        new FieldChange(
                                "priority",
                                "优先级",
                                priority == null ? null : priority.name(),
                                task.getPriority() == null ? null : task.getPriority().name()));
            }
            if (!Objects.equals(dueAt, task.getDueAt())) {
                changes.add(
                        new FieldChange(
                                "dueAt",
                                "截止时间",
                                formatDueAt(dueAt),
                                formatDueAt(task.getDueAt())));
            }
            return changes;
        }

        private static String formatDueAt(LocalDateTime value) {
            return value == null ? null : value.toString();
        }
    }

    private record FieldChange(String fieldKey, String label, String oldValue, String newValue) {}

    /**
     * 若请求中指定了负责人，则校验其必须为该团队成员；{@code assigneeId == null} 表示不指派。
     */
    private static Set<Long> collectUserIds(List<TeamTask> tasks) {
        Set<Long> ids = new LinkedHashSet<>();
        for (TeamTask t : tasks) {
            ids.add(t.getCreatorId());
            if (t.getAssigneeId() != null) {
                ids.add(t.getAssigneeId());
            }
        }
        return ids;
    }

    private Map<Long, String> loadIdToUsername(Set<Long> userIds) {
        if (userIds.isEmpty()) {
            return Map.of();
        }
        return userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getUsername));
    }

    private static TeamTaskVO toVoWithUsernames(
            TeamTask entity, Map<Long, String> idToUsername, Set<Long> memberIds) {
        TeamTaskVO vo = TeamTaskVO.fromEntity(entity);
        vo.setCreatorName(idToUsername.get(entity.getCreatorId()));
        if (entity.getAssigneeId() != null) {
            vo.setAssigneeName(idToUsername.get(entity.getAssigneeId()));
            // 负责人仍存在但已不是当前团队成员 → 已离队（保留在已完成任务上的历史负责人）
            vo.setAssigneeLeftTeam(!memberIds.contains(entity.getAssigneeId()));
        }
        return vo;
    }

    private void requireAssigneeInTeamIfPresent(long teamId, Long assigneeId) {
        if (assigneeId == null) {
            return;
        }
        teamMemberRepository
                .findByTeamIdAndUserId(teamId, assigneeId)
                .orElseThrow(
                        () ->
                                new BusinessException(
                                        ErrorCode.ASSIGNEE_NOT_TEAM_MEMBER, "指派对象不是该团队成员"));
    }

    /**
     * 计算 {@code updateTask} 落库时真正写入的负责人，处理"已离队负责人"的特殊情形：
     * <ul>
     *   <li>旧负责人已离队且请求未改动该负责人：
     *     <ul>
     *       <li>目标状态仍为 DONE → 保留旧负责人（历史留痕），跳过团队成员校验；</li>
     *       <li>目标状态非 DONE（任务被重新开始）→ 自动清空为未分配，等待重新分配。</li>
     *     </ul>
     *   </li>
     *   <li>其余情形 → 按请求指派对象处理，并校验其必须为当前团队成员。</li>
     * </ul>
     */
    private Long resolveEffectiveAssignee(long teamId, TeamTaskRequest request, Long oldAssigneeId) {
        Long requested = request.getAssigneeId();
        // 仅当请求保持原负责人不变时，才需判断其是否已离队；
        // 其余情况（改派 / 清空）按常规校验，调用模式与查询次数与原逻辑一致。
        if (oldAssigneeId != null && Objects.equals(requested, oldAssigneeId)) {
            boolean stillMember =
                    teamMemberRepository.findByTeamIdAndUserId(teamId, oldAssigneeId).isPresent();
            if (!stillMember) {
                // 已离队负责人：DONE 保留历史负责人，任务被重新开始则清空为未分配
                return request.getStatus() == TeamTask.Status.DONE ? oldAssigneeId : null;
            }
            return requested;
        }
        requireAssigneeInTeamIfPresent(teamId, requested);
        return requested;
    }

    /** 当前团队成员 user_id 集合，用于判断负责人是否已离队。 */
    private Set<Long> loadTeamMemberIds(long teamId) {
        return teamMemberRepository.findByTeamId(teamId).stream()
                .map(TeamMember::getUserId)
                .collect(Collectors.toSet());
    }
}
