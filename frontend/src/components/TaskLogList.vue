<template>
  <div class="task-log-list" aria-live="polite">
    <div v-if="loading" class="task-log-state">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span>正在加载操作记录...</span>
    </div>

    <div v-else-if="errorMessage" class="task-log-state task-log-state--error">
      <el-icon><WarningFilled /></el-icon>
      <span>{{ errorMessage }}</span>
      <el-button
        v-if="canRetry"
        class="task-log-state__retry"
        size="small"
        :icon="RefreshRight"
        :loading="loading"
        @click="reload"
      >
        重新加载
      </el-button>
    </div>

    <div v-else-if="logs.length === 0" class="task-log-state">
      <el-icon><Document /></el-icon>
      <span>暂无操作记录</span>
    </div>

    <div v-else class="task-log-items">
      <div v-for="item in logs" :key="item.id" class="task-log-item">
        <div class="task-log-item__marker" aria-hidden="true"></div>
        <div class="task-log-item__content">
          <div class="task-log-item__summary">{{ logSummary(item) }}</div>
          <div class="task-log-item__meta">
            <span>{{ item.actorName || '未知用户' }}</span>
            <span aria-hidden="true">·</span>
            <time :datetime="item.createdAt || undefined">{{ formatDateTime(item.createdAt) }}</time>
          </div>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
import { Document, Loading, RefreshRight, WarningFilled } from '@element-plus/icons-vue'
import { useTaskLogStore } from '@/stores/taskLog'
import { formatDateTime } from '@/utils/date'

const props = defineProps({
  scope: {
    type: String,
    required: true,
    validator: value => ['personal', 'team'].includes(value)
  },
  taskId: {
    type: [String, Number],
    required: true
  },
  teamId: {
    type: [String, Number],
    default: null
  },
  autoLoad: {
    type: Boolean,
    default: true
  }
})

const taskLogStore = useTaskLogStore()
const loading = ref(false)
const errorMessage = ref('')
const errorType = ref('')

const PERMISSION_ERROR_CODES = new Set([40300, 60301, 60302, 60303, 60304, 60308])
const NOT_FOUND_ERROR_CODES = new Set([40400, 60401, 60402, 60404])

const logs = computed(() => {
  if (props.scope === 'team') {
    return taskLogStore.teamLogs(props.teamId, props.taskId)
  }
  return taskLogStore.personalLogs(props.taskId)
})

const canRetry = computed(() => errorType.value === 'request')

function setError(type, message) {
  errorType.value = type
  errorMessage.value = message
}

function errorStatus(error) {
  return error?.response?.status
}

function errorCode(error) {
  const code = error?.code ?? error?.response?.data?.code
  return Number(code)
}

function setRequestError(error) {
  const status = errorStatus(error)
  const code = errorCode(error)

  if (status === 403 || PERMISSION_ERROR_CODES.has(code)) {
    setError('permission', '无权限查看操作记录')
    return
  }

  if (status === 404 || NOT_FOUND_ERROR_CODES.has(code)) {
    setError('not-found', '任务不存在或无法访问')
    return
  }

  setError('request', '操作记录加载失败，请稍后重试')
}

async function loadLogs() {
  if (!props.taskId) {
    setError('config', '缺少任务信息，无法加载操作记录')
    return
  }
  if (props.scope === 'team' && !props.teamId) {
    setError('config', '缺少团队信息，无法加载操作记录')
    return
  }

  loading.value = true
  errorMessage.value = ''
  errorType.value = ''

  try {
    if (props.scope === 'team') {
      await taskLogStore.fetchTeam(props.teamId, props.taskId)
    } else {
      await taskLogStore.fetchPersonal(props.taskId)
    }
  } catch (error) {
    setRequestError(error)
  } finally {
    loading.value = false
  }
}

function reload() {
  return loadLogs()
}

function logSummary(item) {
  if (item.summary) {
    return item.summary
  }

  const actorName = item.actorName || '未知用户'
  return item.action ? `${actorName} 执行了 ${item.action}` : `${actorName} 更新了任务`
}

watch(
  () => [props.scope, props.taskId, props.teamId, props.autoLoad],
  () => {
    if (props.autoLoad) {
      void loadLogs()
    }
  },
  { immediate: true }
)

defineExpose({ reload })
</script>

<style scoped>
.task-log-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.task-log-state {
  min-height: 54px;
  border: 1px dashed var(--border, #334155);
  border-radius: 8px;
  padding: 14px;
  display: flex;
  align-items: center;
  gap: 8px;
  color: var(--text-muted, #94a3b8);
  background: rgba(255, 255, 255, 0.03);
}

.task-log-state--error {
  color: #fca5a5;
}

.task-log-state__retry {
  margin-left: auto;
}

.task-log-items {
  display: flex;
  flex-direction: column;
}

.task-log-item {
  position: relative;
  display: grid;
  grid-template-columns: 12px minmax(0, 1fr);
  gap: 10px;
  padding: 4px 0 16px;
}

.task-log-item:not(:last-child)::before {
  position: absolute;
  top: 16px;
  bottom: 0;
  left: 5px;
  width: 1px;
  background: var(--border, #334155);
  content: '';
}

.task-log-item__marker {
  position: relative;
  z-index: 1;
  width: 11px;
  height: 11px;
  margin-top: 5px;
  border: 2px solid var(--brand, #48a6ff);
  border-radius: 50%;
  background: var(--surface, #0f172a);
}

.task-log-item__content {
  min-width: 0;
}

.task-log-item__summary {
  color: var(--text, #e2e8f0);
  line-height: 1.5;
  overflow-wrap: anywhere;
}

.task-log-item__meta {
  margin-top: 6px;
  display: flex;
  gap: 6px;
  color: var(--text-muted, #94a3b8);
  font-size: 12px;
}

@media (max-width: 520px) {
  .task-log-state--error {
    align-items: flex-start;
    flex-wrap: wrap;
  }

  .task-log-state__retry {
    margin-left: 0;
  }
}
</style>
