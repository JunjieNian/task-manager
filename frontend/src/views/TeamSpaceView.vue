<template>
  <div class="team-space">
    <div class="page-header">
      <div>
        <h2 class="page-header__title">团队空间</h2>
        <p class="page-header__hint">{{ currentTeam?.name || '正在加载团队...' }}</p>
      </div>
      <div class="page-header__actions">
        <el-button @click="router.push('/teams')">返回团队列表</el-button>
        <el-button type="primary" @click="reloadAll" :loading="loading">刷新</el-button>
        <template v-if="currentUserRole === 'Owner'">
          <el-button type="warning" @click="showTransferDialog = true">转让所有权</el-button>
          <el-button type="danger" @click="confirmDissolve">解散团队</el-button>
        </template>
        <el-button v-else @click="confirmLeave">离开团队</el-button>
      </div>
    </div>

    <el-row :gutter="20">
      <el-col :span="8">
        <el-card class="panel-card">
          <div class="panel-header">
            <div>
              <h3>团队成员</h3>
              <p class="panel-subtitle">{{ members.length }} 位成员</p>
            </div>
            <el-button
              v-if="currentUserRole === 'Owner'"
              type="primary"
              size="small"
              @click="showAddMemberDialog"
            >添加成员</el-button>
          </div>

          <el-table v-if="members.length" :data="members" border stripe size="small">
            <el-table-column prop="username" label="用户名" />
            <el-table-column label="角色" width="120">
              <template #default="{ row }">
                <el-tag :type="roleTagType(row.role)">{{ normalizeRole(row.role) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="操作" width="200">
              <template #default="{ row }">
                <template v-if="currentUserRole === 'Owner' && row.userId !== currentUserId">
                  <el-button type="primary" size="small" @click="openRoleDialog(row)">修改角色</el-button>
                  <el-button type="danger" size="small" @click="confirmRemoveMember(row)">移除</el-button>
                </template>
                <span v-else-if="row.userId === currentUserId" class="self-tag">我</span>
              </template>
            </el-table-column>
          </el-table>

          <div v-else class="empty-state">暂无成员</div>
        </el-card>
      </el-col>

      <el-col :span="16">
        <el-card class="panel-card">
          <el-tabs v-model="activeTab" @tab-change="handleTabChange">
            <el-tab-pane label="团队任务" name="tasks">
              <div class="panel-header">
                <div>
                  <p class="panel-subtitle">{{ filteredTasks.length }} 个任务</p>
                </div>
                <el-button
                  v-if="['Admin', 'Owner'].includes(currentUserRole)"
                  type="primary"
                  size="small"
                  @click="openTaskDialog(null)"
                >创建任务</el-button>
              </div>

              <div class="filter-bar">
                <el-input
                  v-model="filters.keyword"
                  placeholder="搜索任务标题"
                  clearable
                  class="filter-keyword"
                  @clear="handleFilterChange"
                  @keyup.enter="handleFilterChange"
                />
                <el-select
                  v-model="filters.status"
                  placeholder="状态筛选"
                  clearable
                  @change="handleFilterChange"
                >
                  <el-option
                    v-for="item in STATUS_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </el-select>
                <el-select
                  v-model="filters.priority"
                  placeholder="优先级筛选"
                  clearable
                  @change="handleFilterChange"
                >
                  <el-option
                    v-for="item in PRIORITY_OPTIONS"
                    :key="item.value"
                    :label="item.label"
                    :value="item.value"
                  />
                </el-select>
                <el-button @click="handleFilterChange">搜索</el-button>
              </div>

              <el-table :data="filteredTasks" stripe border size="small">
                <el-table-column prop="title" label="标题">
                  <template #default="{ row }">
                    <el-button type="primary" link @click="openTaskDetail(row)">{{ row.title }}</el-button>
                  </template>
                </el-table-column>
                <el-table-column label="状态" width="120">
                  <template #default="{ row }">
                    <el-tag :type="statusTagType(row.status)">{{ statusLabel(row.status) }}</el-tag>
                    <el-tag
                      v-if="isTeamDependencyBlocked(row)"
                      class="dependency-blocked-tag"
                      type="warning"
                      size="small"
                      effect="plain"
                    >前置未完成</el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="优先级" width="120">
                  <template #default="{ row }">
                    <el-tag :type="priorityTagType(row.priority)">{{ priorityLabel(row.priority) }}</el-tag>
                  </template>
                </el-table-column>
                <el-table-column label="负责人" width="140">
                  <template #default="{ row }">
                    <el-tag v-if="row.assigneeId == null" type="info" size="small">未分配</el-tag>
                    <el-tag
                      v-else-if="row.assigneeLeftTeam"
                      type="warning"
                      size="small"
                      effect="plain"
                    >
                      {{ getAssigneeName(row) }}
                    </el-tag>
                    <span v-else>{{ getAssigneeName(row) }}</span>
                  </template>
                </el-table-column>
                <el-table-column label="截止时间" width="140">
                  <template #default="{ row }">
                    {{ formatDueDate(row.dueAt) }}
                  </template>
                </el-table-column>
                <el-table-column label="更新时间" width="140">
                  <template #default="{ row }">
                    {{ formatUpdatedAt(row.updatedAt) }}
                  </template>
                </el-table-column>
                <el-table-column label="操作" width="420">
                  <template #default="{ row }">
                    <el-button size="small" @click="openTaskDetail(row, 'logs')">详情/日志</el-button>
                    <el-button size="small" @click="openTaskDetail(row, 'dependencies')">依赖</el-button>
                    <el-button
                      v-if="['Admin', 'Owner'].includes(currentUserRole)"
                      type="primary"
                      size="small"
                      @click="openTaskDialog(row)"
                    >编辑</el-button>
                    <el-button
                      v-if="['Admin', 'Owner'].includes(currentUserRole)"
                      type="danger"
                      size="small"
                      @click="confirmDeleteTask(row)"
                    >删除</el-button>
                    <el-button
                      v-if="canUpdateStatus(row) && row.status !== 'DONE'"
                      type="success"
                      size="small"
                      @click="completeTask(row)"
                    >完成</el-button>
                    <el-button
                      v-if="canReopenLeftAssigneeTask(row)"
                      type="warning"
                      size="small"
                      @click="reopenLeftAssigneeTask(row)"
                    >重新开始</el-button>
                    <el-button
                      v-else-if="canUpdateStatus(row) && row.status === 'DONE'"
                      size="small"
                      @click="changeTaskStatus(row)"
                    >重新开始</el-button>
                    <el-button
                      v-if="canUpdateStatus(row) && row.status === 'TODO'"
                      size="small"
                      @click="changeTaskStatus(row)"
                    >开始</el-button>
                  </template>
                </el-table-column>
              </el-table>

              <div v-if="tasks.length === 0" class="empty-state">暂无任务</div>
            </el-tab-pane>

            <el-tab-pane label="活动日志" name="activities">
              <TeamActivityList :team-id="teamId" />
            </el-tab-pane>
          </el-tabs>
        </el-card>
      </el-col>
    </el-row>

    <!-- 任务详情侧栏（Lab4 操作记录 + Lab3 依赖面板） -->
    <el-drawer
      v-model="taskDetailVisible"
      :title="selectedTask ? `${selectedTask.title} · 任务详情` : '任务详情'"
      size="520px"
      direction="rtl"
    >
      <template v-if="selectedTask">
        <el-tabs v-model="taskDrawerTab" class="task-drawer-tabs">
          <el-tab-pane label="操作记录" name="logs">
            <p class="drawer-section-hint">
              记录该任务的创建、状态变更等关键操作。
            </p>
            <TaskLogList
              ref="taskLogListRef"
              scope="team"
              :team-id="teamId"
              :task-id="selectedTask.id"
            />
          </el-tab-pane>

          <el-tab-pane label="任务详情" name="detail">
            <el-descriptions :column="1" border size="small">
              <el-descriptions-item label="状态">
                <el-tag :type="statusTagType(selectedTask.status)" size="small">
                  {{ statusLabel(selectedTask.status) }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="优先级">
                <el-tag :type="priorityTagType(selectedTask.priority)" size="small">
                  {{ priorityLabel(selectedTask.priority) }}
                </el-tag>
              </el-descriptions-item>
              <el-descriptions-item label="负责人">
                <el-tag
                  v-if="selectedTask.assigneeLeftTeam"
                  type="warning"
                  size="small"
                  effect="plain"
                >
                  {{ getAssigneeName(selectedTask) }}
                </el-tag>
                <span v-else>{{ getAssigneeName(selectedTask) }}</span>
              </el-descriptions-item>
              <el-descriptions-item label="截止时间">
                {{ formatDueDate(selectedTask.dueAt) }}
              </el-descriptions-item>
            </el-descriptions>
          </el-tab-pane>

          <el-tab-pane label="任务依赖" name="dependencies">
            <TaskDependencyPanel
              scope="team"
              :team-id="teamId"
              :task-id="selectedTask.id"
              :editable="['Admin', 'Owner'].includes(currentUserRole)"
              @changed="handleDependencyChanged"
            />
          </el-tab-pane>
        </el-tabs>
      </template>
    </el-drawer>

    <TransferOwnerDialog
      v-model:visible="showTransferDialog"
      :team-id="teamId"
      :team-name="currentTeam?.name || ''"
      :members="members"
      @done="onTransferDone"
    />

    <TeamTaskEditDialog
      v-model:visible="taskDialogVisible"
      :task="editingTask"
      :team-id="teamId"
      :members="members"
      @task-updated="handleTaskUpdated"
    />

    <MemberRoleDialog
      v-model:visible="roleDialogVisible"
      :member="editingMember"
      :team-id="teamId"
      @role-updated="fetchMembers"
    />

    <el-dialog
      v-model="memberDialogVisible"
      title="添加团队成员"
      width="420px"
      :close-on-click-modal="false"
    >
      <el-form
        :model="memberForm"
        ref="memberFormRef"
        :rules="memberRules"
        label-width="80px"
      >
        <el-form-item label="用户名" prop="username">
          <el-input v-model="memberForm.username" placeholder="请输入用户名" />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="memberDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitAddMember" :loading="memberLoading">添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted, computed, watch } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useTeamStore } from '@/stores/team'
import { useAuthStore } from '@/stores/auth'
import { useDependencyStore } from '@/stores/dependency'
import { teamApi } from '@/api/team'
import { teamTaskApi } from '@/api/teamTask'
import TeamTaskEditDialog from '@/components/TeamTaskEditDialog.vue'
import MemberRoleDialog from '@/components/MemberRoleDialog.vue'
import TaskDependencyPanel from '@/components/TaskDependencyPanel.vue'
import TaskLogList from '@/components/TaskLogList.vue'
import TransferOwnerDialog from '@/components/TransferOwnerDialog.vue'
import TeamActivityList from '@/components/TeamActivityList.vue'
import { shouldShowNetworkError } from '@/utils/requestError'
import {
  statusLabel,
  statusTagType,
  priorityLabel,
  priorityTagType,
  STATUS_OPTIONS,
  PRIORITY_OPTIONS
} from '@/constants/task'

const route = useRoute()
const router = useRouter()
const teamStore = useTeamStore()
const authStore = useAuthStore()
const dependencyStore = useDependencyStore()
const teamId = computed(() => String(route.params.id || ''))
const currentUserId = computed(() => authStore.userInfo?.id)

const currentTeam = ref(null)
const members = ref([])
const tasks = ref([])
const currentUserRole = ref('Member')
const loading = ref(false)

const editingTask = ref(null)
const taskDialogVisible = ref(false)
const roleDialogVisible = ref(false)
const editingMember = ref(null)
const memberDialogVisible = ref(false)
const memberLoading = ref(false)
const selectedTask = ref(null)
const taskDetailVisible = ref(false)
const taskDrawerTab = ref('logs')
const taskLogListRef = ref(null)
const memberFormRef = ref(null)
const memberForm = reactive({ username: '' })

const showTransferDialog = ref(false)

const activeTab = ref('tasks')

const filters = reactive({
  keyword: '',
  status: '',
  priority: ''
})

/** 后端返回 OWNER/ADMIN/MEMBER，前端统一用 Owner/Admin/Member */
const normalizeRole = (role) => {
  if (!role) return 'Member'
  const map = { OWNER: 'Owner', ADMIN: 'Admin', MEMBER: 'Member' }
  return map[role] || role
}

const roleTagType = (role) => {
  const r = normalizeRole(role)
  if (r === 'Owner') return 'danger'
  if (r === 'Admin') return 'warning'
  return 'success'
}

const loadTeam = async () => {
  try {
    const data = await teamStore.fetchTeamDetail(teamId.value)
    currentTeam.value = data
    currentUserRole.value = normalizeRole(data?.currentUserRole)
  } catch (error) {
    if (error?.code === 60401 || error?.response?.status === 404) {
      ElMessage.error('团队不存在或已被解散')
      router.push('/teams')
    } else {
      ElMessage.error('团队信息加载失败')
    }
  }
}

const fetchMembers = async () => {
  try {
    members.value = await teamStore.fetchMembers(teamId.value)
  } catch (error) {
    ElMessage.error('成员列表加载失败')
  }
}

const fetchTasks = async () => {
  try {
    const res = await teamTaskApi.list(teamId.value)
    tasks.value = res.data || []

    if (selectedTask.value) {
      const refreshedTask = tasks.value.find(task => task.id === selectedTask.value.id)
      selectedTask.value = refreshedTask || null
      taskDetailVisible.value = Boolean(refreshedTask) && taskDetailVisible.value
    }

    await loadTeamDependencyBadges()
    openTaskFromRouteQuery()
  } catch (error) {
    ElMessage.error('任务列表加载失败')
  }
}

/** 为团队任务列表拉取依赖摘要，显示受阻状态 */
const loadTeamDependencyBadges = async () => {
  await Promise.all(tasks.value.map(async (task) => {
    try {
      await dependencyStore.fetchTeam(teamId.value, task.id)
    } catch {
      // 单个任务依赖加载失败不阻塞团队任务列表展示
    }
  }))
}

const reloadAll = async () => {
  if (!teamId.value) return
  loading.value = true
  try {
    await loadTeam()
    await fetchMembers()
    await fetchTasks()
  } catch (error) {
    ElMessage.error('数据加载失败，请刷新页面')
  } finally {
    loading.value = false
  }
}

onMounted(reloadAll)

watch(
  () => route.params.id,
  (newTeamId, oldTeamId) => {
    if (!newTeamId || newTeamId === oldTeamId) return
    selectedTask.value = null
    taskDetailVisible.value = false
    void reloadAll()
  }
)

watch(
  () => [route.query.taskId, route.query.panel, tasks.value.length],
  () => {
    if (!tasks.value.length) return
    void openTaskFromRouteQuery()
  }
)

const showAddMemberDialog = () => {
  memberForm.username = ''
  memberDialogVisible.value = true
}

const submitAddMember = async () => {
  try {
    await memberFormRef.value.validate()
    memberLoading.value = true
    await teamStore.addMember(teamId.value, { username: memberForm.username })
    ElMessage.success('成员添加成功')
    memberDialogVisible.value = false
    await fetchMembers()
  } catch (error) {
    ElMessage.error('添加成员失败')
  } finally {
    memberLoading.value = false
  }
}

const openRoleDialog = (member) => {
  if (member.userId === currentUserId.value) {
    ElMessage.warning('不能修改自己的角色')
    return
  }
  editingMember.value = member
  roleDialogVisible.value = true
}

/** 打开任务详情侧栏（Lab4 操作记录 / Lab3 依赖面板） */
const openTaskDetail = (task, tab = 'logs') => {
  selectedTask.value = task
  taskDrawerTab.value = tab
  taskDetailVisible.value = true
}

const refreshSelectedTaskLog = async (taskId = selectedTask.value?.id) => {
  if (!taskDetailVisible.value || !taskId || selectedTask.value?.id !== taskId) return
  await taskLogListRef.value?.reload()
}

const openTaskFromRouteQuery = async () => {
  const routeTaskId = Number(route.query.taskId)
  if (!routeTaskId) return

  const matchedTask = tasks.value.find(task => Number(task.id) === routeTaskId)
  if (!matchedTask) return

  activeTab.value = 'tasks'
  openTaskDetail(matchedTask, route.query.panel === 'dependency' ? 'dependencies' : 'logs')

  if (route.query.panel === 'dependency') {
    await router.replace({ name: 'TeamSpace', params: { id: teamId.value } })
  }
}

const handleDependencyChanged = async () => {
  const taskId = selectedTask.value?.id
  await fetchTasks()
  await refreshSelectedTaskLog(taskId)
}

const handleTaskUpdated = async () => {
  const taskId = editingTask.value?.id
  await fetchTasks()
  await refreshSelectedTaskLog(taskId)
}

const completeTask = async (task) => {
  try {
    await teamTaskApi.patchStatus(teamId.value, task.id, { status: 'DONE' })
    ElMessage.success('任务已完成')
    await fetchTasks()
    await refreshSelectedTaskLog(task.id)
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      ElMessage.error('操作失败')
    }
  }
}

const confirmRemoveMember = async (member) => {
  try {
    await ElMessageBox.confirm(
      `确认将 ${member.username} 移出团队？`,
      '移除成员',
      { confirmButtonText: '确认移除', cancelButtonText: '取消', type: 'warning' }
    )
    await teamApi.removeMember(teamId.value, member.userId)
    ElMessage.success('成员已移除')
    await fetchMembers()
    await fetchTasks()
    await refreshSelectedTaskLog(selectedTask.value?.id)
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('移除失败')
    }
  }
}

const openTaskDialog = (task = null) => {
  editingTask.value = task
  taskDialogVisible.value = true
}

const confirmDeleteTask = async (task) => {
  try {
    await ElMessageBox.confirm('确认删除此任务？', '删除任务', {
      confirmButtonText: '确认',
      cancelButtonText: '取消',
      type: 'warning'
    })
    await teamTaskApi.remove(teamId.value, task.id)
    ElMessage.success('任务已删除')
    await fetchTasks()
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('删除失败')
    }
  }
}

const canUpdateStatus = (task) => {
  return task.assigneeId === currentUserId.value
}

const canManageTeamTasks = () => ['Admin', 'Owner'].includes(currentUserRole.value)

const canReopenLeftAssigneeTask = (task) => {
  return canManageTeamTasks() && task.status === 'DONE' && task.assigneeLeftTeam
}

const isTeamDependencyBlocked = (task) => {
  const deps = dependencyStore.team[`${teamId.value}:${task.id}`] || []
  return deps.some(dep => dep.dependsOnStatus !== 'DONE')
}

const changeTaskStatus = async (task) => {
  try {
    const nextStatus =
      task.status === 'TODO'
        ? 'IN_PROGRESS'
        : task.status === 'IN_PROGRESS'
        ? 'DONE'
        : 'TODO'
    await teamTaskApi.patchStatus(teamId.value, task.id, { status: nextStatus })
    ElMessage.success('任务状态已更新')
    await fetchTasks()
    await refreshSelectedTaskLog(task.id)
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      ElMessage.error('更新状态失败')
    }
  }
}

const buildTaskUpdatePayload = (task, overrides = {}) => ({
  title: task.title,
  description: task.description || null,
  priority: task.priority || 'MEDIUM',
  status: task.status || 'TODO',
  assigneeId: task.assigneeId ?? null,
  dueAt: task.dueAt,
  ...overrides
})

const reopenLeftAssigneeTask = async (task) => {
  try {
    await ElMessageBox.confirm(
      '该任务的负责人已离队。重新开始后负责人将自动清空为未分配，请再指派给当前成员。',
      '重新开始任务',
      { confirmButtonText: '确认重新开始', cancelButtonText: '取消', type: 'warning' }
    )
    await teamTaskApi.update(teamId.value, task.id, buildTaskUpdatePayload(task, { status: 'TODO' }))
    ElMessage.success('任务已重新开始，负责人已清空为未分配')
    await fetchTasks()
    await refreshSelectedTaskLog(task.id)
  } catch (error) {
    if (error !== 'cancel' && shouldShowNetworkError(error)) {
      ElMessage.error('更新状态失败')
    }
  }
}

const getAssigneeName = (task) => {
  if (task.assigneeId == null) return '未分配'
  const baseName =
    task.assigneeName ||
    task.assignee?.username ||
    members.value.find(m => m.userId === task.assigneeId)?.username ||
    `用户 ${task.assigneeId}`
  if (task.assigneeLeftTeam) {
    return `${baseName}（已离队）`
  }
  const member = members.value.find(m => m.userId === task.assigneeId)
  return member?.username || baseName
}

const formatDueDate = (value) => value ? value.split(/[T ]/)[0] : '-'

const formatUpdatedAt = (value) => value ? value.split(/[T ]/)[0] : '-'

const filteredTasks = computed(() => {
  return tasks.value.filter(task => {
    if (filters.keyword && !task.title.toLowerCase().includes(filters.keyword.toLowerCase())) return false
    if (filters.status && task.status !== filters.status) return false
    if (filters.priority && task.priority !== filters.priority) return false
    return true
  })
})

const handleFilterChange = () => {
}

const handleTabChange = (tabName) => {
  if (tabName === 'activities') {
    teamStore.fetchActivities(teamId.value)
  }
}

const confirmLeave = async () => {
  try {
    await ElMessageBox.confirm(
      '确认离开此团队？离开后将无法访问团队资源。',
      '离开团队',
      { confirmButtonText: '确认离开', cancelButtonText: '取消', type: 'warning' }
    )
    await teamStore.leaveTeam(teamId.value)
    ElMessage.success('已成功离开团队')
    router.push('/teams')
  } catch (error) {
    if (error !== 'cancel') {
      if (error?.code === 60308) {
        ElMessage.error('Owner 不能直接离开，请先转让所有权')
      } else {
        ElMessage.error('操作失败')
      }
    }
  }
}

const confirmDissolve = async () => {
  try {
    await ElMessageBox.confirm(
      '确认解散此团队？此操作将永久删除团队及所有相关数据，不可撤销！',
      '解散团队',
      { confirmButtonText: '确认解散', cancelButtonText: '取消', type: 'error' }
    )
    await teamStore.dissolveTeam(teamId.value)
    ElMessage.success('团队已解散')
    router.push('/teams')
  } catch (error) {
    if (error !== 'cancel') {
      ElMessage.error('操作失败')
    }
  }
}

const onTransferDone = async () => {
  await reloadAll()
}
</script>

<style scoped>
.team-space {
  min-height: 100vh;
  padding: 24px;
  background: #0f172a;
  color: #e2e8f0;
}

.task-drawer-tabs {
  min-height: 100%;
}

.drawer-section-hint {
  margin: 0 0 12px;
  color: #94a3b8;
  font-size: 13px;
  line-height: 1.6;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 20px;
}

.page-header__actions {
  display: flex;
  gap: 8px;
  align-items: center;
}

.page-header__title {
  margin: 0;
}

.page-header__hint {
  margin-top: 8px;
  color: #94a3b8;
}

.panel-card {
  background: #111827;
  border-color: #1f2937;
}

.panel-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 16px;
}

.panel-subtitle {
  margin-top: 6px;
  color: #94a3b8;
}

.empty-state {
  padding: 24px;
  color: #94a3b8;
  text-align: center;
}

.filter-bar {
  display: flex;
  gap: 12px;
  margin-bottom: 16px;
  flex-wrap: wrap;
  padding: 12px;
  border-radius: 8px;
  border: 1px solid #374151;
  background: rgba(255, 255, 255, 0.04);
}

.filter-keyword {
  width: 200px;
}

.dependency-blocked-tag {
  margin-left: 6px;
}

:deep(.el-tabs__item) {
  color: #94a3b8;
}

:deep(.el-tabs__item.is-active) {
  color: #48a6ff;
}

:deep(.el-tabs__nav-wrap::after) {
  background-color: #1f2937;
}
</style>
