<template>
  <div class="task-detail-container">
    <div class="page-header">
      <el-button class="page-header__back" @click="router.push('/tasks')">返回列表</el-button>
      <div class="page-header__actions">
        <el-button
          v-if="task"
          :type="task.status === 'DONE' ? 'info' : 'success'"
          :loading="statusLoading"
          @click="handleQuickStatus"
        >
          {{ task.status === 'DONE' ? '重新开始' : '完成' }}
        </el-button>
        <el-button type="primary" @click="router.push(`/tasks/${taskId}/edit`)">
          编辑
        </el-button>
      </div>
    </div>

    <el-card v-loading="taskStore.loading">
      <template v-if="task">
        <h2 class="task-title">{{ task.title }}</h2>

        <el-descriptions :column="1" border>
          <el-descriptions-item label="状态">
            <el-tag :type="statusTagType(task.status)" size="small">
              {{ statusLabel(task.status) }}
            </el-tag>
          </el-descriptions-item>

          <el-descriptions-item label="优先级">
            <el-tag :type="priorityTagType(task.priority)" size="small" effect="plain">
              {{ priorityLabel(task.priority) }}
            </el-tag>
          </el-descriptions-item>

          <el-descriptions-item label="截止时间">
            {{ formatDateTime(task.dueAt) }}
          </el-descriptions-item>

          <el-descriptions-item label="创建时间">
            {{ formatDateTime(task.createdAt) }}
          </el-descriptions-item>

          <el-descriptions-item label="更新时间">
            {{ formatDateTime(task.updatedAt) }}
          </el-descriptions-item>
        </el-descriptions>

        <div class="task-description-section">
          <h3>描述</h3>
          <div class="task-description-block">
            <p class="task-description">{{ task.description || '暂无描述' }}</p>
          </div>
        </div>

        <!-- Lab3：任务依赖区 -->
        <div class="task-dependency-section">
          <h3>任务依赖</h3>
          <TaskDependencyPanel
            scope="personal"
            :task-id="taskId"
            :editable="true"
            @changed="handleDependencyChanged"
          />
        </div>

        <div class="task-log-section">
          <h3>操作记录</h3>
          <TaskLogList
            ref="taskLogListRef"
            scope="personal"
            :task-id="taskId"
          />
        </div>
      </template>

      <el-empty v-else-if="!taskStore.loading" description="任务不存在" />
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useTaskStore } from '@/stores/task'
import { formatDateTime } from '@/utils/date'
import { shouldShowNetworkError } from '@/utils/requestError'
import { statusLabel, statusTagType, priorityLabel, priorityTagType } from '@/constants/task'
import TaskDependencyPanel from '@/components/TaskDependencyPanel.vue'
import TaskLogList from '@/components/TaskLogList.vue'

const route = useRoute()
const router = useRouter()
const taskStore = useTaskStore()

const taskId = computed(() => route.params.id)
const task = computed(() => taskStore.currentTask)
const statusLoading = ref(false)
const taskLogListRef = ref(null)

/** 页面挂载时根据路由参数加载任务详情 */
onMounted(async () => {
  try {
    await taskStore.fetchTask(taskId.value)
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      console.error('[TaskDetailView] fetchTask', err)
      ElMessage.error('网络异常，请稍后重试')
    }
  }
})

async function handleQuickStatus() {
  if (!task.value) return

  const targetStatus = task.value.status === 'DONE' ? 'TODO' : 'DONE'
  const successMessage = targetStatus === 'DONE' ? '任务已完成' : '任务已重新开始'

  statusLoading.value = true
  try {
    const res = await taskStore.changeTaskStatus(task.value, targetStatus)
    if (res.code === 0) {
      ElMessage.success(successMessage)
      await taskStore.fetchTask(taskId.value)
      await taskLogListRef.value?.reload()
    }
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      console.error('[TaskDetailView] handleQuickStatus', err)
      ElMessage.error('网络异常，请稍后重试')
    }
  } finally {
    statusLoading.value = false
  }
}

async function handleDependencyChanged() {
  await taskLogListRef.value?.reload()
}
</script>

<style scoped>
.task-detail-container {
  max-width: 800px;
  margin: 0 auto;
}

.page-header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  gap: var(--space-2);
  margin-bottom: var(--space-4);
}

.page-header__actions {
  display: flex;
  align-items: center;
  gap: var(--space-2);
}

.page-header__back {
  border: 1px solid var(--border);
  background: rgba(255, 255, 255, 0.06);
  color: var(--text);
}

.page-header__back:hover {
  border-color: rgba(72, 166, 255, 0.45);
  color: var(--brand);
}

.task-title {
  margin: 0 0 var(--space-4);
  font-size: 22px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--text);
  line-height: 1.35;
}

.task-description-section {
  margin-top: var(--space-4);
}

.task-dependency-section {
  margin-top: var(--space-4);
}

.task-log-section {
  margin-top: var(--space-4);
}

.task-dependency-section h3,
.task-log-section h3 {
  margin: 0 0 var(--space-2);
  font-size: 15px;
  font-weight: 600;
  color: var(--text-muted);
}

.task-description-section h3 {
  margin: 0 0 var(--space-2);
  font-size: 15px;
  font-weight: 600;
  color: var(--text-muted);
}

.task-description-block {
  border-radius: var(--radius-card);
  border: 1px solid var(--border);
  background: rgba(255, 255, 255, 0.04);
  padding: var(--space-3);
}

.task-description {
  margin: 0;
  line-height: 1.65;
  white-space: pre-wrap;
  color: var(--text);
  font-variant-numeric: tabular-nums;
}
</style>
