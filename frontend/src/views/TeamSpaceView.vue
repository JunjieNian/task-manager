<template>
  <div class="team-space">
    <div class="page-header">
      <div>
        <h2 class="page-header__title">团队空间</h2>
        <p class="page-header__hint">{{ currentTeam?.name || '正在加载团队...' }}</p>
      </div>
    </div>

    <el-row :gutter="20">
      <el-col :span="8">
        <!-- 成员区域与 Commit 2 相同 -->
      </el-col>

      <el-col :span="16">
        <el-card class="panel-card">
          <div class="panel-header">
            <div>
              <h3>团队任务</h3>
              <p class="panel-subtitle">{{ tasks.length }} 个任务</p>
            </div>
            <el-button
              v-if="['Admin', 'Owner'].includes(currentUserRole)"
              type="primary"
              size="small"
              @click="openTaskDialog(null)"
            >创建任务</el-button>
          </div>

          <el-table :data="tasks" stripe border size="small">
            <el-table-column prop="title" label="标题" />
            <el-table-column label="状态" width="120">
              <template #default="{ row }">
                <el-tag :type="statusTagType(row.status)">{{ statusLabel(row.status) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="优先级" width="120">
              <template #default="{ row }">
                <el-tag :type="priorityTagType(row.priority)">{{ priorityLabel(row.priority) }}</el-tag>
              </template>
            </el-table-column>
            <el-table-column label="负责人" prop="assigneeName" width="140">
              <template #default="{ row }">
                {{ row.assigneeName || row.assignee?.username || '未分配' }}
              </template>
            </el-table-column>
            <el-table-column label="截止" prop="dueDate" width="140">
              <template #default="{ row }">
                {{ formatDueDate(row.dueDate) }}
              </template>
            </el-table-column>
            <el-table-column label="操作" width="280">
              <template #default="{ row }">
                <el-button
                  v-if="['Admin', 'Owner'].includes(currentUserRole)"
                  type="primary"
                  size="mini"
                  @click="openTaskDialog(row)"
                >编辑</el-button>
                <el-button
                  v-if="['Admin', 'Owner'].includes(currentUserRole)"
                  type="danger"
                  size="mini"
                  @click="confirmDeleteTask(row)"
                >删除</el-button>
                <el-button
                  v-if="canUpdateStatus(row)"
                  type="success"
                  size="mini"
                  @click="changeTaskStatus(row)"
                >修改状态</el-button>
              </template>
            </el-table-column>
          </el-table>

          <div v-if="tasks.length === 0" class="empty-state">暂无任务</div>
        </el-card>
      </el-col>
    </el-row>

    <!-- 这里暂用简单的任务编辑对话框逻辑，Commit 4 再替换为组件 -->
    <el-dialog
      v-model="taskDialogVisible"
      :title="editingTask ? '编辑任务' : '创建任务'"
      width="560px"
      :close-on-click-modal="false"
    >
      <el-form ref="taskFormRef" :model="taskForm" :rules="taskRules" label-width="90px">
        <el-form-item label="标题" prop="title">
          <el-input v-model="taskForm.title" placeholder="请输入任务标题" />
        </el-form-item>

        <el-form-item label="优先级" prop="priority">
          <el-select v-model="taskForm.priority" placeholder="请选择优先级">
            <el-option label="低" value="LOW" />
            <el-option label="中" value="MEDIUM" />
            <el-option label="高" value="HIGH" />
          </el-select>
        </el-form-item>

        <el-form-item label="截止日期" prop="dueDate">
          <el-date-picker
            v-model="taskForm.dueDate"
            type="date"
            placeholder="选择截止日期"
            format="YYYY-MM-DD"
            value-format="YYYY-MM-DD"
            style="width: 100%"
          />
        </el-form-item>
      </el-form>

      <template #footer>
        <el-button @click="taskDialogVisible = false">取消</el-button>
        <el-button type="primary" @click="submitTaskForm">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { ref, reactive, onMounted } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage, ElMessageBox } from 'element-plus'
import { useTeamStore } from '@/stores/team'
import { teamTaskApi } from '@/api/teamTask'
import MemberRoleDialog from '@/components/MemberRoleDialog.vue'
import {
  statusLabel,
  statusTagType,
  priorityLabel,
  priorityTagType
} from '@/constants/task'

const route = useRoute()
const teamStore = useTeamStore()
const teamId = String(route.params.id || '')

const currentTeam = ref(null)
const members = ref([])
const tasks = ref([])
const currentUserRole = ref('Member')

const roleDialogVisible = ref(false)
const editingMember = ref(null)
const memberDialogVisible = ref(false)
const memberLoading = ref(false)
const memberFormRef = ref(null)
const memberForm = reactive({ username: '' })

const taskDialogVisible = ref(false)
const taskFormRef = ref(null)
const taskForm = reactive({
  title: '',
  priority: 'MEDIUM',
  dueDate: ''
})
const taskRules = {
  title: [{ required: true, message: '请输入标题', trigger: 'blur' }],
  priority: [{ required: true, message: '请选择优先级', trigger: 'change' }]
}

const roleTagType = (role) => {
  if (role === 'Owner') return 'danger'
  if (role === 'Admin') return 'warning'
  return 'success'
}

const loadTeam = async () => {
  const data = await teamStore.fetchTeamDetail(teamId)
  currentTeam.value = data
  currentUserRole.value = data?.currentUserRole || 'Member'
}

const fetchMembers = async () => {
  members.value = await teamStore.fetchMembers(teamId)
}

const fetchTasks = async () => {
  const res = await teamTaskApi.list(teamId)
  tasks.value = res.data || []
}

const reloadAll = async () => {
  await loadTeam()
  await fetchMembers()
  await fetchTasks()
}

onMounted(reloadAll)

const showAddMemberDialog = () => {
  memberForm.username = ''
  memberDialogVisible.value = true
}

const submitAddMember = async () => {
  await memberFormRef.value.validate()
  await teamStore.addMember(teamId, { username: memberForm.username })
  await fetchMembers()
  memberDialogVisible.value = false
}

const openRoleDialog = (member) => {
  editingMember.value = member
  roleDialogVisible.value = true
}

const openTaskDialog = (task = null) => {
  editingTask.value = task
  taskDialogVisible.value = true
  if (task) {
    taskForm.title = task.title
    taskForm.priority = task.priority
    taskForm.dueDate = task.dueDate ? task.dueDate.split('T')[0] : ''
  } else {
    taskForm.title = ''
    taskForm.priority = 'MEDIUM'
    taskForm.dueDate = ''
  }
}

const submitTaskForm = async () => {
  await taskFormRef.value.validate()

  if (editingTask.value?.id) {
    await teamTaskApi.update(teamId, editingTask.value.id, {
      title: taskForm.title,
      description: editingTask.value.description || '',
      priority: taskForm.priority,
      assigneeId: editingTask.value.assigneeId || currentTeam.value.currentUserId,
      dueDate: taskForm.dueDate
    })
    ElMessage.success('任务已更新')
  } else {
    await teamTaskApi.create(teamId, {
      title: taskForm.title,
      description: '',
      priority: taskForm.priority,
      assigneeId: currentTeam.value?.currentUserId,
      dueDate: taskForm.dueDate
    })
    ElMessage.success('任务已创建')
  }
  taskDialogVisible.value = false
  await fetchTasks()
}

const confirmDeleteTask = async (task) => {
  await ElMessageBox.confirm('确认删除此任务？', '删除任务', {
    confirmButtonText: '确认',
    cancelButtonText: '取消',
    type: 'warning'
  })
  await teamTaskApi.remove(teamId, task.id)
  ElMessage.success('任务已删除')
  await fetchTasks()
}

const canUpdateStatus = (task) => {
  if (['Admin', 'Owner'].includes(currentUserRole.value)) return true
  return task.assigneeId === currentTeam.value?.currentUserId
}

const changeTaskStatus = async (task) => {
  const nextStatus =
    task.status === 'TODO'
      ? 'IN_PROGRESS'
      : task.status === 'IN_PROGRESS'
      ? 'DONE'
      : 'TODO'
  await teamTaskApi.patchStatus(teamId, task.id, { status: nextStatus })
  ElMessage.success('状态已更新')
  await fetchTasks()
}

const formatDueDate = (value) => value ? value.split('T')[0] : '-'
</script>