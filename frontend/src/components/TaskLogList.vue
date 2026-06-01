<template>
  <div class="task-log-list">
    <div v-if="loading" class="task-log-state">正在加载操作记录...</div>
    <div v-else-if="errorMessage" class="task-log-state task-log-state--error">
      {{ errorMessage }}
    </div>
    <div v-else-if="logs.length === 0" class="task-log-state">暂无操作记录</div>
    <div v-else class="task-log-items">
      <div v-for="item in logs" :key="item.id" class="task-log-item">
        <div class="task-log-item__summary">
          {{ item.summary || `${item.actorName || '未知用户'} 执行了 ${item.action}` }}
        </div>
        <div class="task-log-item__meta">
          <span>{{ item.actorName || '未知用户' }}</span>
          <span>·</span>
          <span>{{ formatDateTime(item.createdAt) }}</span>
        </div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { computed, ref, watch } from 'vue'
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

const logs = computed(() => {
  if (props.scope === 'team') {
    return taskLogStore.team[`${props.teamId}:${props.taskId}`] || []
  }
  return taskLogStore.personal[String(props.taskId)] || []
})

async function loadLogs() {
  if (!props.autoLoad || !props.taskId) {
    return
  }
  if (props.scope === 'team' && !props.teamId) {
    return
  }

  loading.value = true
  errorMessage.value = ''

  try {
    if (props.scope === 'team') {
      await taskLogStore.fetchTeam(props.teamId, props.taskId)
    } else {
      await taskLogStore.fetchPersonal(props.taskId)
    }
  } catch (error) {
    errorMessage.value = error?.message || '操作记录加载失败'
  } finally {
    loading.value = false
  }
}

watch(
  () => [props.scope, props.taskId, props.teamId, props.autoLoad],
  () => {
    void loadLogs()
  },
  { immediate: true }
)
</script>

<style scoped>
.task-log-list {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.task-log-state {
  border: 1px dashed var(--border, #334155);
  border-radius: 12px;
  padding: 14px;
  color: var(--text-muted, #94a3b8);
  background: rgba(255, 255, 255, 0.03);
}

.task-log-state--error {
  color: #fca5a5;
}

.task-log-items {
  display: flex;
  flex-direction: column;
  gap: 10px;
}

.task-log-item {
  border: 1px solid var(--border, #334155);
  border-radius: 12px;
  background: rgba(255, 255, 255, 0.04);
  padding: 12px 14px;
}

.task-log-item__summary {
  color: var(--text, #e2e8f0);
  line-height: 1.6;
}

.task-log-item__meta {
  margin-top: 6px;
  display: flex;
  gap: 6px;
  color: var(--text-muted, #94a3b8);
  font-size: 12px;
}
</style>
