<template>
  <div class="task-detail-container">
    <div class="page-header">
      <el-button @click="router.push('/tasks')">返回列表</el-button>
      <el-button type="primary" @click="router.push(`/tasks/${taskId}/edit`)">
        编辑
      </el-button>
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
          <p class="task-description">{{ task.description || '暂无描述' }}</p>
        </div>
      </template>

      <el-empty v-else-if="!taskStore.loading" description="任务不存在" />
    </el-card>
  </div>
</template>

<script setup>
import { computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useTaskStore } from '@/stores/task'
import { formatDateTime } from '@/utils/date'
import { shouldShowNetworkError } from '@/utils/requestError'
import { statusLabel, statusTagType, priorityLabel, priorityTagType } from '@/constants/task'

const route = useRoute()
const router = useRouter()
const taskStore = useTaskStore()

const taskId = computed(() => route.params.id)
const task = computed(() => taskStore.currentTask)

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
</script>

<style scoped>
.task-detail-container {
  max-width: 800px;
  margin: 0 auto;
  padding: 24px;
}

.page-header {
  display: flex;
  justify-content: space-between;
  margin-bottom: 20px;
}

.task-title {
  margin: 0 0 20px;
  font-size: 22px;
}

.task-description-section {
  margin-top: 24px;
}

.task-description-section h3 {
  margin-bottom: 8px;
  font-size: 16px;
  color: #606266;
}

.task-description {
  line-height: 1.6;
  white-space: pre-wrap;
  color: #303133;
}
</style>
