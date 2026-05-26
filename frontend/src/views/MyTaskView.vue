<template>
  <div class="my-task-container">
    <div class="page-header">
      <div class="page-header__text">
        <h2 class="page-header__title">我的任务</h2>
        <p class="page-header__hint">统一查看个人任务和分配给我的团队任务</p>
      </div>
      <div class="page-header__actions">
        <el-button @click="router.push('/teams')">查看团队</el-button>
        <el-button type="primary" @click="router.push('/tasks/create')">新建个人任务</el-button>
      </div>
    </div>

    <div class="summary-grid">
      <el-card v-for="card in summaryCards" :key="card.label" class="summary-card">
        <div class="summary-card__label">{{ card.label }}</div>
        <div class="summary-card__value">{{ card.value }}</div>
        <div class="summary-card__hint">{{ card.hint }}</div>
      </el-card>
    </div>

    <el-card class="task-section">
      <template #header>
        <div class="task-section__header">
          <div>
            <div class="task-section__title">分配给我的团队任务</div>
            <div class="task-section__subtitle">汇总所有团队中分配给你的任务</div>
          </div>
          <el-button :loading="myTaskStore.loading" @click="loadTeamTasks">刷新</el-button>
        </div>
      </template>

      <el-table v-loading="myTaskStore.loading" :data="myTaskStore.tasks" stripe style="width: 100%">
        <el-table-column prop="teamName" label="来源团队" min-width="180">
          <template #default="{ row }">
            <button type="button" class="table-link" @click="goToTeam(row.teamId)">
              {{ row.teamName || `团队 #${row.teamId}` }}
            </button>
          </template>
        </el-table-column>

        <el-table-column prop="title" label="任务标题" min-width="220" />

        <el-table-column prop="status" label="状态" width="120" align="center">
          <template #default="{ row }">
            <el-tag :type="statusTagType(row.status)" size="small">
              {{ statusLabel(row.status) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="priority" label="优先级" width="110" align="center">
          <template #default="{ row }">
            <el-tag :type="priorityTagType(row.priority)" size="small" effect="plain">
              {{ priorityLabel(row.priority) }}
            </el-tag>
          </template>
        </el-table-column>

        <el-table-column prop="dueAt" label="截止时间" width="170" align="center">
          <template #default="{ row }">
            {{ formatDateTime(row.dueAt) }}
          </template>
        </el-table-column>

        <el-table-column label="操作" width="280" align="center" fixed="right">
          <template #default="{ row }">
            <el-button size="small" @click="goToTeamTaskDependencies(row)">依赖</el-button>
            <el-button
              size="small"
              :type="row.status === 'DONE' ? 'info' : 'success'"
              @click="handleTeamTaskQuickStatus(row)"
            >
              {{ row.status === 'DONE' ? '重新开始' : '完成' }}
            </el-button>
            <el-button size="small" @click="goToTeam(row.teamId)">进入团队空间</el-button>
          </template>
        </el-table-column>
      </el-table>

      <el-empty
        v-if="!myTaskStore.loading && !myTaskStore.tasks.length"
        description="当前没有分配给你的团队任务"
      >
        <el-button @click="router.push('/teams')">前往查看团队</el-button>
      </el-empty>
    </el-card>

    <el-card class="task-section">
      <template #header>
        <div class="task-section__header">
          <div>
            <div class="task-section__title">个人任务</div>
            <div class="task-section__subtitle">你自己创建的个人待办事项</div>
          </div>
          <el-button :loading="taskStore.loading" @click="loadPersonalTasks">刷新</el-button>
        </div>
      </template>

      <template v-if="taskStore.tasks.length || taskStore.loading">
        <el-table v-loading="taskStore.loading" :data="taskStore.tasks" stripe style="width: 100%">
          <el-table-column prop="title" label="任务标题" min-width="220">
            <template #default="{ row }">
              <button type="button" class="table-link" @click="goToPersonalTask(row.id)">
                {{ row.title }}
              </button>
            </template>
          </el-table-column>

          <el-table-column prop="status" label="状态" width="120" align="center">
            <template #default="{ row }">
              <el-tag :type="statusTagType(row.status)" size="small">
                {{ statusLabel(row.status) }}
              </el-tag>
            </template>
          </el-table-column>

          <el-table-column prop="priority" label="优先级" width="110" align="center">
            <template #default="{ row }">
              <el-tag :type="priorityTagType(row.priority)" size="small" effect="plain">
                {{ priorityLabel(row.priority) }}
              </el-tag>
            </template>
          </el-table-column>

          <el-table-column prop="dueAt" label="截止时间" width="170" align="center">
            <template #default="{ row }">
              {{ formatDateTime(row.dueAt) }}
            </template>
          </el-table-column>

          <el-table-column label="操作" width="240" align="center" fixed="right">
            <template #default="{ row }">
              <el-button size="small" @click="openPersonalDependency(row)">依赖</el-button>
              <el-button
                size="small"
                :type="row.status === 'DONE' ? 'info' : 'success'"
                @click="handlePersonalTaskQuickStatus(row)"
              >
                {{ row.status === 'DONE' ? '重新开始' : '完成' }}
              </el-button>
              <el-button size="small" @click="goToPersonalTask(row.id)">查看</el-button>
            </template>
          </el-table-column>
        </el-table>

        <div class="pagination-wrapper">
          <el-pagination
            v-model:current-page="pagination.page"
            v-model:page-size="pagination.pageSize"
            :page-sizes="PAGE_SIZE_OPTIONS"
            :total="taskStore.total"
            layout="total, sizes, prev, pager, next"
            @size-change="loadPersonalTasks"
            @current-change="loadPersonalTasks"
          />
        </div>
      </template>

      <el-empty v-else description="你还没有创建个人任务">
        <el-button type="primary" @click="router.push('/tasks/create')">创建个人任务</el-button>
      </el-empty>
    </el-card>

    <el-drawer
      v-model="personalDependencyVisible"
      :title="personalDependencyTitle || '任务依赖'"
      size="440px"
      direction="rtl"
    >
      <TaskDependencyPanel
        v-if="personalDependencyTaskId != null"
        scope="personal"
        :task-id="personalDependencyTaskId"
        :editable="true"
        @changed="handlePersonalDependencyChanged"
      />
    </el-drawer>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useMyTaskStore } from '@/stores/myTask'
import { useTaskStore } from '@/stores/task'
import { teamTaskApi } from '@/api/teamTask'
import TaskDependencyPanel from '@/components/TaskDependencyPanel.vue'
import {
  DEFAULT_PAGE_SIZE,
  PAGE_SIZE_OPTIONS,
  priorityLabel,
  priorityTagType,
  statusLabel,
  statusTagType
} from '@/constants/task'
import { formatDateTime } from '@/utils/date'
import { shouldShowNetworkError } from '@/utils/requestError'

const router = useRouter()
const myTaskStore = useMyTaskStore()
const taskStore = useTaskStore()

const pagination = reactive({
  page: 1,
  pageSize: DEFAULT_PAGE_SIZE
})

const personalDependencyVisible = ref(false)
const personalDependencyTaskId = ref(null)
const personalDependencyTitle = ref('')

const summaryCards = computed(() => {
  const personalTasks = taskStore.tasks
  const teamTasks = myTaskStore.tasks
  const allTasks = [...personalTasks, ...teamTasks]

  return [
    {
      label: '全部任务',
      value: taskStore.total + teamTasks.length,
      hint: '个人任务与团队任务的合计数量'
    },
    {
      label: '团队任务',
      value: teamTasks.length,
      hint: '来自各团队分配给你的任务'
    },
    {
      label: '进行中',
      value: allTasks.filter(task => task.status === 'IN_PROGRESS').length,
      hint: '需要优先持续推进的事项'
    }
  ]
})

async function loadPersonalTasks() {
  try {
    await taskStore.fetchTasks({
      page: pagination.page,
      pageSize: pagination.pageSize
    })
  } catch (error) {
    if (shouldShowNetworkError(error)) {
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

async function loadTeamTasks() {
  try {
    await myTaskStore.fetchMyTasks()
  } catch (error) {
    if (shouldShowNetworkError(error)) {
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

async function loadAllTasks() {
  await Promise.all([loadPersonalTasks(), loadTeamTasks()])
}

function goToPersonalTask(taskId) {
  router.push({ name: 'TaskDetail', params: { id: taskId } })
}

function openPersonalDependency(task) {
  personalDependencyTaskId.value = task.id
  personalDependencyTitle.value = task.title
  personalDependencyVisible.value = true
}

async function handlePersonalDependencyChanged() {
  await loadPersonalTasks()
}

async function handlePersonalTaskQuickStatus(task) {
  const targetStatus = task.status === 'DONE' ? 'TODO' : 'DONE'
  const successMessage = targetStatus === 'DONE' ? '个人任务已完成' : '个人任务已重新开始'

  try {
    const res = await taskStore.changeTaskStatus(task, targetStatus)
    if (res.code === 0) {
      ElMessage.success(successMessage)
      await loadPersonalTasks()
    }
  } catch (error) {
    if (shouldShowNetworkError(error)) {
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

async function handleTeamTaskQuickStatus(task) {
  const targetStatus = task.status === 'DONE' ? 'TODO' : 'DONE'
  const successMessage = targetStatus === 'DONE' ? '团队任务已完成' : '团队任务已重新开始'

  try {
    const res = await teamTaskApi.patchStatus(task.teamId, task.taskId ?? task.id, { status: targetStatus })
    if (res.code === 0) {
      ElMessage.success(successMessage)
      await loadTeamTasks()
    }
  } catch (error) {
    if (shouldShowNetworkError(error)) {
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

function goToTeam(teamId) {
  router.push({ name: 'TeamSpace', params: { id: teamId } })
}

function goToTeamTaskDependencies(task) {
  router.push({
    name: 'TeamSpace',
    params: { id: task.teamId },
    query: {
      taskId: String(task.taskId ?? task.id),
      panel: 'dependency'
    }
  })
}

onMounted(() => {
  loadAllTasks()
})
</script>

<style scoped>
.my-task-container {
  max-width: 1280px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.page-header__title {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: 0.02em;
  background: linear-gradient(135deg, #eaf2ff 0%, var(--brand) 55%, var(--brand-2) 100%);
  -webkit-background-clip: text;
  background-clip: text;
  color: transparent;
}

.page-header__hint {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--text-muted);
}

.page-header__actions {
  display: flex;
  gap: var(--space-2);
  flex-wrap: wrap;
}

.summary-grid {
  display: grid;
  grid-template-columns: repeat(auto-fit, minmax(220px, 1fr));
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.summary-card__label {
  font-size: 13px;
  color: var(--text-muted);
}

.summary-card__value {
  margin-top: var(--space-2);
  font-size: 30px;
  font-weight: 700;
  color: var(--text);
}

.summary-card__hint {
  margin-top: 6px;
  font-size: 12px;
  line-height: 1.6;
  color: var(--text-faint);
}

.task-section + .task-section {
  margin-top: var(--space-4);
}

.task-section__header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-2);
}

.task-section__title {
  font-size: 18px;
  font-weight: 700;
  color: var(--text);
}

.task-section__subtitle {
  margin-top: 6px;
  font-size: 12px;
  color: var(--text-muted);
}

.table-link {
  padding: 0;
  border: none;
  background: transparent;
  color: var(--brand);
  font-weight: 600;
  cursor: pointer;
}

.table-link:hover {
  color: var(--brand-2);
  text-decoration: underline;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--space-3);
}

@media (max-width: 860px) {
  .page-header,
  .task-section__header {
    flex-direction: column;
  }
}
</style>
