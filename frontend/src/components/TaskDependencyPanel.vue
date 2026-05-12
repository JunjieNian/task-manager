<!--
  任务依赖面板（Lab3）。
  支持个人任务和团队任务两种 scope，展示前置任务列表，
  提供添加 / 移除依赖操作，并在存在未完成前置任务时显示 DONE 阻塞提示。
-->
<template>
  <div class="task-dependency-panel">
    <!-- DONE 阻塞提示 -->
    <el-alert
      v-if="hasUnfinishedPredecessors"
      type="warning"
      :closable="false"
      show-icon
      class="dep-block-alert"
    >
      该任务有 {{ unfinishedCount }} 个前置任务未完成，无法标记为已完成
    </el-alert>

    <!-- 前置任务列表 -->
    <div class="dep-section">
      <div class="dep-section__header">
        <span class="dep-section__title">前置任务 ({{ predecessors.length }})</span>
        <el-button
          v-if="editable"
          type="primary"
          size="small"
          @click="openAddDialog"
        >添加依赖</el-button>
      </div>

      <div v-if="depStore.loading" v-loading="true" class="dep-loading-box" />
      <template v-else>
        <div v-if="predecessors.length === 0" class="dep-empty">暂无前置任务</div>
        <div v-else class="dep-list">
          <div
            v-for="dep in predecessors"
            :key="dep.id"
            class="dep-item"
            :class="{ 'dep-item--blocked': dep.dependsOnStatus !== 'DONE' }"
          >
            <div class="dep-item__info">
              <span class="dep-item__title">{{ dep.dependsOnTitle || `任务 #${dep.dependsOnTaskId}` }}</span>
              <el-tag :type="statusTagType(dep.dependsOnStatus)" size="small">
                {{ statusLabel(dep.dependsOnStatus) }}
              </el-tag>
            </div>
            <el-button
              v-if="editable"
              type="danger"
              size="small"
              text
              @click="confirmRemove(dep)"
            >移除</el-button>
          </div>
        </div>
      </template>
    </div>

    <!-- 添加依赖弹窗 -->
    <el-dialog
      v-model="addDialogVisible"
      title="添加前置任务"
      width="500px"
      :close-on-click-modal="false"
      append-to-body
    >
      <el-alert
        v-if="addError"
        type="error"
        :title="addError"
        :closable="true"
        show-icon
        style="margin-bottom: 16px"
        @close="addError = ''"
      />
      <el-form label-position="top">
        <el-form-item label="选择前置任务">
          <el-select
            v-model="selectedDependsOnId"
            filterable
            placeholder="请搜索并选择任务"
            style="width: 100%"
            :loading="loadingCandidates"
          >
            <el-option
              v-for="t in candidateTasks"
              :key="t.id"
              :label="t.title"
              :value="t.id"
            >
              <span style="float: left">{{ t.title }}</span>
              <el-tag
                style="float: right; margin-left: 8px"
                :type="statusTagType(t.status)"
                size="small"
              >{{ statusLabel(t.status) }}</el-tag>
            </el-option>
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="addDialogVisible = false">取消</el-button>
        <el-button
          type="primary"
          :disabled="!selectedDependsOnId"
          :loading="adding"
          @click="handleAdd"
        >确认添加</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, computed, watch, onMounted } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useDependencyStore } from '@/stores/dependency'
import { taskApi } from '@/api/task'
import { teamTaskApi } from '@/api/teamTask'
import { statusLabel, statusTagType } from '@/constants/task'

const props = defineProps({
  /** 'personal' 或 'team'，决定调哪套 API */
  scope: {
    type: String,
    required: true,
    validator: v => ['personal', 'team'].includes(v)
  },
  /** 团队 ID，scope === 'team' 时必填 */
  teamId: {
    type: [Number, String],
    default: null
  },
  /** 当前任务 ID */
  taskId: {
    type: [Number, String],
    required: true
  },
  /** 当前用户能否编辑（个人任务为 owner，团队任务为 Admin/Owner） */
  editable: {
    type: Boolean,
    default: false
  }
})

const depStore = useDependencyStore()

/** 当前任务的前置任务列表 */
const predecessors = computed(() => {
  if (props.scope === 'personal') {
    return depStore.personal[props.taskId] || []
  }
  const key = `${props.teamId}:${props.taskId}`
  return depStore.team[key] || []
})

/** 未完成的前置任务数量 */
const unfinishedCount = computed(() =>
  predecessors.value.filter(d => d.dependsOnStatus !== 'DONE').length
)

/** 是否存在未完成的前置任务 */
const hasUnfinishedPredecessors = computed(() => unfinishedCount.value > 0)

/** 从 store 加载依赖数据 */
async function loadDependencies() {
  try {
    if (props.scope === 'personal') {
      await depStore.fetchPersonal(props.taskId)
    } else {
      await depStore.fetchTeam(props.teamId, props.taskId)
    }
  } catch {
    // 请求拦截器已处理错误提示
  }
}

// ---- 添加依赖 ----
const addDialogVisible = ref(false)
const selectedDependsOnId = ref(null)
const adding = ref(false)
const addError = ref('')
const loadingCandidates = ref(false)
const allTasks = ref([])

/** 可选的候选任务（排除自身和已有的前置任务） */
const candidateTasks = computed(() => {
  const existingIds = new Set(predecessors.value.map(d => Number(d.dependsOnTaskId)))
  existingIds.add(Number(props.taskId))
  return allTasks.value.filter(t => !existingIds.has(Number(t.id)))
})

/** 加载候选任务列表 */
async function fetchCandidates() {
  loadingCandidates.value = true
  try {
    if (props.scope === 'personal') {
      const res = await taskApi.list({ pageSize: 200 })
      allTasks.value = res.data?.list || []
    } else {
      const res = await teamTaskApi.list(props.teamId)
      allTasks.value = res.data || []
    }
  } catch {
    allTasks.value = []
  } finally {
    loadingCandidates.value = false
  }
}

/** 打开添加弹窗 */
function openAddDialog() {
  selectedDependsOnId.value = null
  addError.value = ''
  addDialogVisible.value = true
  fetchCandidates()
}

/** 确认添加依赖 */
async function handleAdd() {
  if (!selectedDependsOnId.value) return
  adding.value = true
  addError.value = ''
  try {
    if (props.scope === 'personal') {
      await depStore.addPersonal(props.taskId, selectedDependsOnId.value)
    } else {
      await depStore.addTeam(props.teamId, props.taskId, selectedDependsOnId.value)
    }
    ElMessage.success('前置任务添加成功')
    addDialogVisible.value = false
  } catch (err) {
    if (err?.code === 60306) {
      addError.value = '添加失败：会产生循环依赖'
    } else if (err?.code === 60307) {
      addError.value = '添加失败：不能跨作用域添加依赖'
    }
    // 其他错误由请求拦截器统一处理
  } finally {
    adding.value = false
  }
}

// ---- 移除依赖 ----

/** 确认并移除依赖 */
async function confirmRemove(dep) {
  const depTitle = dep.dependsOnTitle || `任务 #${dep.dependsOnTaskId}`
  try {
    await ElMessageBox.confirm(
      `确认移除前置任务「${depTitle}」？`,
      '移除依赖',
      { confirmButtonText: '确认移除', cancelButtonText: '取消', type: 'warning' }
    )
  } catch {
    return
  }
  try {
    if (props.scope === 'personal') {
      await depStore.removePersonal(props.taskId, dep.dependsOnTaskId)
    } else {
      await depStore.removeTeam(props.teamId, props.taskId, dep.dependsOnTaskId)
    }
    ElMessage.success('依赖已移除')
  } catch {
    // 请求拦截器已处理错误提示
  }
}

// 监听 taskId 变化重新加载
watch(() => props.taskId, (newId) => {
  if (newId) loadDependencies()
})

onMounted(() => {
  if (props.taskId) loadDependencies()
})
</script>

<style scoped>
.dep-block-alert {
  margin-bottom: 12px;
}

.dep-section__header {
  display: flex;
  justify-content: space-between;
  align-items: center;
  margin-bottom: 10px;
}

.dep-section__title {
  font-size: 14px;
  font-weight: 600;
  color: #94a3b8;
}

.dep-loading-box {
  height: 60px;
}

.dep-empty {
  padding: 16px;
  text-align: center;
  color: #94a3b8;
  font-size: 13px;
  border: 1px dashed #475569;
  border-radius: 6px;
}

.dep-list {
  display: flex;
  flex-direction: column;
  gap: 8px;
}

.dep-item {
  display: flex;
  justify-content: space-between;
  align-items: center;
  padding: 8px 12px;
  border: 1px solid #334155;
  border-radius: 6px;
  background: rgba(255, 255, 255, 0.03);
  transition: border-color 0.2s;
}

.dep-item--blocked {
  border-color: #854d0e;
  background: rgba(234, 179, 8, 0.06);
}

.dep-item__info {
  display: flex;
  align-items: center;
  gap: 8px;
  min-width: 0;
  flex: 1;
}

.dep-item__title {
  font-size: 14px;
  color: #e2e8f0;
  overflow: hidden;
  text-overflow: ellipsis;
  white-space: nowrap;
}
</style>
