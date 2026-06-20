<template>
  <el-dialog
    :model-value="visible"
    @update:model-value="$emit('update:visible', $event)"
    :title="isEdit ? '编辑任务' : '创建任务'"
    width="560px"
    :close-on-click-modal="false"
  >
    <el-form ref="formRef" :model="form" :rules="rules" label-width="90px">
      <el-form-item label="标题" prop="title">
        <el-input v-model="form.title" placeholder="请输入任务标题" />
      </el-form-item>

      <el-form-item label="描述" prop="description">
        <el-input
          type="textarea"
          v-model="form.description"
          rows="4"
          placeholder="请输入任务描述"
        />
      </el-form-item>

      <el-form-item label="优先级" prop="priority">
        <el-select v-model="form.priority" placeholder="请选择优先级">
          <el-option label="低" value="LOW" />
          <el-option label="中" value="MEDIUM" />
          <el-option label="高" value="HIGH" />
        </el-select>
      </el-form-item>

      <el-form-item label="负责人" prop="assigneeId">
        <el-select v-model="form.assigneeId" placeholder="请选择负责人" clearable>
          <el-option
            v-for="member in assigneeOptions"
            :key="member.userId"
            :label="member.username"
            :value="member.userId"
            :disabled="member.disabled"
          />
        </el-select>
      </el-form-item>

      <el-form-item label="截止日期" prop="dueDate">
        <el-date-picker
          v-model="form.dueDate"
          type="date"
          placeholder="选择截止日期"
          format="YYYY-MM-DD"
          value-format="YYYY-MM-DD"
          style="width: 100%"
        />
      </el-form-item>
    </el-form>

    <template #footer>
      <el-button @click="closeDialog">取消</el-button>
      <el-button type="primary" :loading="loading" @click="handleSubmit">
        {{ isEdit ? '保存修改' : '创建任务' }}
      </el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { computed, ref, watch, reactive } from 'vue'
import { ElMessage } from 'element-plus'
import { teamTaskApi } from '@/api/teamTask'
import { shouldShowNetworkError } from '@/utils/requestError'

const props = defineProps({
  visible: Boolean,
  task: Object,
  teamId: String,
  members: Array
})
const emit = defineEmits(['update:visible', 'task-updated'])

const formRef = ref(null)
const loading = ref(false)
const isEdit = ref(false)

const assigneeOptions = computed(() => {
  const list = Array.isArray(props.members) ? [...props.members] : []
  const task = props.task
  if (
    task?.assigneeLeftTeam &&
    task.assigneeId != null &&
    !list.some(member => member.userId === task.assigneeId)
  ) {
    list.unshift({
      userId: task.assigneeId,
      username: `${task.assigneeName || `用户 ${task.assigneeId}`}（已离队）`,
      disabled: true
    })
  }
  return list
})

const form = reactive({
  title: '',
  description: '',
  priority: 'MEDIUM',
  status: 'TODO',
  assigneeId: '',
  dueDate: ''
})

const rules = {
  title: [{ required: true, message: '请输入任务标题', trigger: 'blur' }],
  priority: [{ required: true, message: '请选择优先级', trigger: 'change' }],
  dueDate: [{ required: true, message: '请选择截止日期', trigger: 'change' }]
}

watch(
  () => props.task,
  (task) => {
    if (task) {
      isEdit.value = true
      form.title = task.title || ''
      form.description = task.description || ''
      form.priority = task.priority || 'MEDIUM'
      form.status = task.status || 'TODO'
      form.assigneeId = task.assigneeId || ''
      form.dueDate = task.dueAt ? task.dueAt.split(/[T ]/)[0] : ''
    } else {
      isEdit.value = false
      form.title = ''
      form.description = ''
      form.priority = 'MEDIUM'
      form.status = 'TODO'
      form.assigneeId = ''
      form.dueDate = ''
    }
  },
  { immediate: true }
)

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
    loading.value = true
    const payload = {
      title: form.title,
      description: form.description,
      priority: form.priority,
      status: form.status,
      assigneeId: form.assigneeId || null,
      dueAt: form.dueDate ? form.dueDate + ' 23:59:59' : null
    }
    if (isEdit.value && props.task?.id) {
      await teamTaskApi.update(props.teamId, props.task.id, payload)
      ElMessage.success('任务已更新')
    } else {
      await teamTaskApi.create(props.teamId, payload)
      ElMessage.success('任务已创建')
    }
    emit('task-updated')
    closeDialog()
  } catch (error) {
    if (shouldShowNetworkError(error)) {
      ElMessage.error('操作失败，请重试')
    }
  } finally {
    loading.value = false
  }
}

const closeDialog = () => {
  emit('update:visible', false)
}
</script>

<style scoped>
:deep(.el-dialog) {
  background-color: #0f172a !important;
}
:deep(.el-dialog__header),
:deep(.el-dialog__body),
:deep(.el-dialog__footer) {
  background-color: #0f172a !important;
  color: #e2e8f0 !important;
}
</style>
