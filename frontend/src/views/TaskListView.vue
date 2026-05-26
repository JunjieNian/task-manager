<template>
  <div class="task-list-container">
    <div class="page-header">
      <div class="page-header__text">
        <h2 class="page-header__title">我的任务</h2>
        <p class="page-header__hint">按状态与截止时间快速处理待办</p>
      </div>
      <el-button type="primary" @click="handleCreate">新建任务</el-button>
    </div>

    <!-- 筛选栏 -->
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

    <!-- 任务表格 -->
    <el-table
      v-loading="taskStore.loading"
      :data="taskStore.tasks"
      stripe
      style="width: 100%"
    >
      <el-table-column prop="title" label="标题" min-width="180">
        <template #default="{ row }">
          <router-link :to="`/tasks/${row.id}`" class="task-title-link">
            {{ row.title }}
          </router-link>
        </template>
      </el-table-column>

      <el-table-column prop="status" label="状态" width="120" align="center">
        <template #default="{ row }">
          <el-tag :type="statusTagType(row.status)" size="small">
            {{ statusLabel(row.status) }}
          </el-tag>
          <el-tag
            v-if="isDependencyBlocked(row)"
            class="dependency-blocked-tag"
            type="warning"
            size="small"
            effect="plain"
          >前置未完成</el-tag>
        </template>
      </el-table-column>

      <el-table-column prop="priority" label="优先级" width="100" align="center">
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

      <el-table-column prop="updatedAt" label="更新时间" width="170" align="center">
        <template #default="{ row }">
          {{ formatDateTime(row.updatedAt) }}
        </template>
      </el-table-column>

      <el-table-column label="操作" width="240" align="center" fixed="right">
        <template #default="{ row }">
          <el-button size="small" @click="openDependencyDrawer(row)">依赖</el-button>
          <el-button
            size="small"
            :type="row.status === 'DONE' ? 'info' : 'success'"
            @click="handleQuickStatus(row)"
          >
            {{ row.status === 'DONE' ? '重新开始' : '完成' }}
          </el-button>
          <el-button size="small" type="danger" @click="handleDelete(row)">删除</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 分页 -->
    <div class="pagination-wrapper">
      <el-pagination
        v-model:current-page="pagination.page"
        v-model:page-size="pagination.pageSize"
        :total="taskStore.total"
        :page-sizes="PAGE_SIZE_OPTIONS"
        layout="total, sizes, prev, pager, next"
        @size-change="loadTasks"
        @current-change="loadTasks"
      />
    </div>

    <el-drawer
      v-model="dependencyDrawerVisible"
      :title="dependencyDrawerTitle || '任务依赖'"
      size="440px"
      direction="rtl"
    >
      <TaskDependencyPanel
        v-if="selectedDependencyTaskId != null"
        scope="personal"
        :task-id="selectedDependencyTaskId"
        :editable="true"
        @changed="handleDependencyChanged"
      />
    </el-drawer>
  </div>
</template>

<script setup>
import { reactive, ref, onMounted } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessageBox, ElMessage } from 'element-plus'
import { useTaskStore } from '@/stores/task'
import { useDependencyStore } from '@/stores/dependency'
import { formatDateTime } from '@/utils/date'
import { shouldShowNetworkError } from '@/utils/requestError'
import TaskDependencyPanel from '@/components/TaskDependencyPanel.vue'
import {
  STATUS_OPTIONS,
  PRIORITY_OPTIONS,
  DEFAULT_PAGE_SIZE,
  PAGE_SIZE_OPTIONS,
  statusLabel,
  statusTagType,
  priorityLabel,
  priorityTagType
} from '@/constants/task'

const router = useRouter()
const taskStore = useTaskStore()
const dependencyStore = useDependencyStore()

const filters = reactive({
  keyword: '',
  status: '',
  priority: ''
})

const pagination = reactive({
  page: 1,
  pageSize: DEFAULT_PAGE_SIZE
})

const dependencyDrawerVisible = ref(false)
const selectedDependencyTaskId = ref(null)
const dependencyDrawerTitle = ref('')

/** 加载任务列表，合并筛选条件和分页参数 */
async function loadTasks() {
  const params = {
    page: pagination.page,
    pageSize: pagination.pageSize
  }
  if (filters.keyword) params.keyword = filters.keyword
  if (filters.status) params.status = filters.status
  if (filters.priority) params.priority = filters.priority

  try {
    await taskStore.fetchTasks(params)
    await loadDependencyBadges()
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      console.error('[TaskListView] loadTasks', err)
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

/** 为当前页任务拉取依赖摘要，列表中展示 DONE 阻塞徽标 */
async function loadDependencyBadges() {
  await Promise.all(taskStore.tasks.map(async (task) => {
    try {
      await dependencyStore.fetchPersonal(task.id)
    } catch {
      // 单个任务依赖加载失败不阻塞主列表展示
    }
  }))
}

function isDependencyBlocked(task) {
  if (task.status === 'DONE') return false
  const deps = dependencyStore.personal[task.id] || []
  return deps.some(dep => dep.dependsOnStatus !== 'DONE')
}

/** 筛选条件变更时重置到第一页再加载 */
function handleFilterChange() {
  pagination.page = 1
  loadTasks()
}

function handleCreate() {
  router.push('/tasks/create')
}

function openDependencyDrawer(row) {
  selectedDependencyTaskId.value = row.id
  dependencyDrawerTitle.value = row.title
  dependencyDrawerVisible.value = true
}

async function handleDependencyChanged() {
  await loadDependencyBadges()
}

async function handleQuickStatus(row) {
  const targetStatus = row.status === 'DONE' ? 'TODO' : 'DONE'
  const successMessage = targetStatus === 'DONE' ? '任务已完成' : '任务已重新开始'

  try {
    const res = await taskStore.changeTaskStatus(row, targetStatus)
    if (res.code === 0) {
      ElMessage.success(successMessage)
      await loadTasks()
    }
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      console.error('[TaskListView] handleQuickStatus', err)
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

/** 删除任务，弹窗确认后调用接口 */
async function handleDelete(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除任务「${row.title}」吗？`,
      '确认删除',
      { confirmButtonText: '删除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }

  try {
    const res = await taskStore.deleteTask(row.id)
    if (res.code === 0) {
      ElMessage.success('删除成功')
      loadTasks()
    } else {
      ElMessage.error(res.message || '删除失败')
    }
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      console.error('[TaskListView] handleDelete', err)
      ElMessage.error('网络异常，请稍后重试')
    }
  }
}

onMounted(() => {
  loadTasks()
})
</script>

<style scoped>
.task-list-container {
  max-width: 1100px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: flex-start;
  gap: var(--space-3);
  margin-bottom: var(--space-4);
}

.page-header__text {
  min-width: 0;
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

.filter-bar {
  display: flex;
  gap: var(--space-2);
  margin-bottom: var(--space-3);
  flex-wrap: wrap;
  padding: var(--space-3);
  border-radius: var(--radius-card);
  border: 1px solid var(--border);
  background: rgba(255, 255, 255, 0.04);
  backdrop-filter: blur(10px);
}

.filter-keyword {
  width: 240px;
}

.pagination-wrapper {
  display: flex;
  justify-content: flex-end;
  margin-top: var(--space-3);
}

.dependency-blocked-tag {
  margin-left: 6px;
}

.task-title-link {
  color: var(--brand);
  font-weight: 600;
  text-decoration: none;
  transition: color 0.15s ease;
}

.task-title-link:hover {
  color: var(--brand-2);
  text-decoration: underline;
}
</style>
