<template>
  <div class="team-activity-list">
    <div v-if="loading" class="activity-loading">
      <el-icon class="is-loading"><Loading /></el-icon>
      <span>加载中...</span>
    </div>

    <div v-else-if="activities.length === 0" class="activity-empty">暂无活动记录</div>

    <div v-else>
      <div
        v-for="item in activities"
        :key="item.id"
        class="activity-item"
        @click="togglePayload(item.id)"
      >
        <div class="activity-item__icon" :class="actionIconClass(item.action)">
          {{ actionIcon(item.action) }}
        </div>
        <div class="activity-item__content">
          <div class="activity-item__text">
            <strong>{{ item.actorName || `用户#${item.actorId}` }}</strong>
            {{ actionText(item) }}
          </div>
          <div class="activity-item__time">{{ relativeTime(item.createdAt) }}</div>
          <div
            v-if="expandedId === item.id && item.payloadJson"
            class="activity-item__payload"
          >
            <pre>{{ formatPayload(item.payloadJson) }}</pre>
          </div>
        </div>
      </div>

      <div v-if="hasMore" class="activity-more">
        <el-button size="small" @click="loadMore" :loading="loadingMore">
          加载更多
        </el-button>
      </div>
    </div>
  </div>
</template>

<script setup>
import { ref, computed, onMounted, watch } from 'vue'
import { Loading } from '@element-plus/icons-vue'
import { useTeamStore } from '@/stores/team'

const props = defineProps({
  teamId: { type: [Number, String], required: true }
})

const teamStore = useTeamStore()

const loading = ref(false)
const loadingMore = ref(false)
const expandedId = ref(null)
const offset = ref(0)
const pageSize = 20

const activities = computed(() => teamStore.activities)
const hasMore = computed(() => activities.value.length >= offset.value + pageSize)

const ACTION_TEXT_MAP = {
  TASK_CREATED: '创建了任务',
  TASK_UPDATED: '更新了任务',
  TASK_DELETED: '删除了任务',
  TASK_STATUS_CHANGED: '更改了任务状态',
  MEMBER_JOINED: '加入了团队',
  MEMBER_LEFT: '离开了团队',
  MEMBER_REMOVED: '被移出了团队',
  MEMBER_ROLE_CHANGED: '更改了成员角色',
  OWNER_TRANSFERRED: '转让了团队所有权',
  TEAM_DISSOLVED: '解散了团队',
  DEPENDENCY_ADDED: '添加了任务依赖',
  DEPENDENCY_REMOVED: '移除了任务依赖'
}

const ACTION_ICON_MAP = {
  TASK_CREATED: '✦',
  TASK_UPDATED: '✎',
  TASK_DELETED: '✕',
  TASK_STATUS_CHANGED: '↻',
  MEMBER_JOINED: '＋',
  MEMBER_LEFT: '←',
  MEMBER_REMOVED: '－',
  MEMBER_ROLE_CHANGED: '★',
  OWNER_TRANSFERRED: '⇄',
  TEAM_DISSOLVED: '⊘',
  DEPENDENCY_ADDED: '⟶',
  DEPENDENCY_REMOVED: '⟵'
}

const ACTION_ICON_CLASS_MAP = {
  TASK_CREATED: 'icon--task',
  TASK_UPDATED: 'icon--task',
  TASK_DELETED: 'icon--danger',
  TASK_STATUS_CHANGED: 'icon--task',
  MEMBER_JOINED: 'icon--member',
  MEMBER_LEFT: 'icon--member',
  MEMBER_REMOVED: 'icon--danger',
  MEMBER_ROLE_CHANGED: 'icon--member',
  OWNER_TRANSFERRED: 'icon--owner',
  TEAM_DISSOLVED: 'icon--danger',
  DEPENDENCY_ADDED: 'icon--dep',
  DEPENDENCY_REMOVED: 'icon--dep'
}

const TARGET_TYPE_LABEL = {
  TEAM_TASK: '任务',
  TEAM_MEMBER: '成员',
  DEPENDENCY: '依赖',
  TEAM: '团队'
}

function actionText(item) {
  if (item.action === 'MEMBER_REMOVED') {
    return item.targetId ? `移除了成员（成员 #${item.targetId}）` : '移除了成员'
  }

  const base = ACTION_TEXT_MAP[item.action] || item.action
  const targetLabel = TARGET_TYPE_LABEL[item.targetType] || ''
  if (item.targetId && targetLabel) {
    return `${base}（${targetLabel} #${item.targetId}）`
  }
  return base
}

function actionIcon(action) {
  return ACTION_ICON_MAP[action] || '•'
}

function actionIconClass(action) {
  return ACTION_ICON_CLASS_MAP[action] || 'icon--default'
}

function relativeTime(dateStr) {
  if (!dateStr) return ''
  const date = new Date(dateStr.replace(/-/g, '/'))
  const now = Date.now()
  const diff = now - date.getTime()
  if (diff < 0) return '刚刚'
  const seconds = Math.floor(diff / 1000)
  if (seconds < 60) return '刚刚'
  const minutes = Math.floor(seconds / 60)
  if (minutes < 60) return `${minutes} 分钟前`
  const hours = Math.floor(minutes / 60)
  if (hours < 24) return `${hours} 小时前`
  const days = Math.floor(hours / 24)
  if (days < 30) return `${days} 天前`
  return dateStr.slice(0, 10)
}

function formatPayload(json) {
  try {
    return JSON.stringify(JSON.parse(json), null, 2)
  } catch {
    return json
  }
}

function togglePayload(id) {
  expandedId.value = expandedId.value === id ? null : id
}

async function fetchActivities(isLoadMore = false) {
  if (!props.teamId) return
  if (isLoadMore) {
    loadingMore.value = true
  } else {
    loading.value = true
  }
  try {
    await teamStore.fetchActivities(props.teamId, {
      limit: pageSize,
      offset: isLoadMore ? offset.value + pageSize : 0
    })
    if (isLoadMore) {
      offset.value += pageSize
    } else {
      offset.value = 0
    }
  } catch {
    // silent
  } finally {
    loading.value = false
    loadingMore.value = false
  }
}

function loadMore() {
  fetchActivities(true)
}

watch(() => props.teamId, (newId) => {
  if (newId) {
    offset.value = 0
    fetchActivities()
  }
})

onMounted(() => {
  if (props.teamId) {
    fetchActivities()
  }
})
</script>

<style scoped>
.team-activity-list {
  padding: 4px 0;
}

.activity-loading,
.activity-empty {
  padding: 24px;
  color: #94a3b8;
  text-align: center;
  font-size: 13px;
}

.activity-loading {
  display: flex;
  align-items: center;
  justify-content: center;
  gap: 6px;
}

.activity-item {
  display: flex;
  gap: 12px;
  padding: 10px 12px;
  border-radius: 8px;
  cursor: pointer;
  transition: background 0.15s ease;
}

.activity-item:hover {
  background: rgba(255, 255, 255, 0.04);
}

.activity-item__icon {
  width: 32px;
  height: 32px;
  border-radius: 8px;
  display: flex;
  align-items: center;
  justify-content: center;
  font-size: 14px;
  flex-shrink: 0;
}

.icon--task {
  background: rgba(72, 166, 255, 0.12);
  color: #48a6ff;
}

.icon--member {
  background: rgba(82, 196, 26, 0.12);
  color: #52c41a;
}

.icon--owner {
  background: rgba(250, 173, 20, 0.12);
  color: #faad14;
}

.icon--danger {
  background: rgba(255, 77, 79, 0.12);
  color: #ff4d4f;
}

.icon--dep {
  background: rgba(145, 109, 213, 0.12);
  color: #916dd5;
}

.icon--default {
  background: rgba(148, 163, 184, 0.12);
  color: #94a3b8;
}

.activity-item__content {
  flex: 1;
  min-width: 0;
}

.activity-item__text {
  font-size: 13px;
  line-height: 1.6;
  color: #e2e8f0;
}

.activity-item__text strong {
  color: #48a6ff;
  font-weight: 600;
}

.activity-item__time {
  margin-top: 2px;
  font-size: 12px;
  color: #64748b;
}

.activity-item__payload {
  margin-top: 8px;
  padding: 8px 12px;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.04);
  border: 1px solid #1f2937;
  overflow-x: auto;
}

.activity-item__payload pre {
  margin: 0;
  font-size: 12px;
  line-height: 1.5;
  color: #94a3b8;
  white-space: pre-wrap;
  word-break: break-all;
}

.activity-more {
  margin-top: 12px;
  text-align: center;
}
</style>
