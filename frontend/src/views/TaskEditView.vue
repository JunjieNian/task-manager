<template>
  <div class="task-edit-container">
    <div class="page-header">
      <div class="page-header__text">
        <h2 class="page-header__title">{{ isEdit ? '编辑任务' : '新建任务' }}</h2>
        <p class="page-header__hint">
          {{ isEdit ? '修改后将按最新内容保存' : '填写任务信息并创建' }}
        </p>
      </div>
    </div>

    <el-card v-loading="loading">
      <el-form
        ref="formRef"
        :model="form"
        :rules="formRules"
        label-width="80px"
        @submit.prevent="handleSubmit"
      >
        <el-form-item label="标题" prop="title">
          <el-input
            v-model="form.title"
            :maxlength="TITLE_MAX_LENGTH"
            show-word-limit
          />
        </el-form-item>

        <el-form-item label="描述" prop="description">
          <el-input
            v-model="form.description"
            type="textarea"
            :rows="4"
            :maxlength="DESCRIPTION_MAX_LENGTH"
            show-word-limit
          />
        </el-form-item>

        <el-form-item label="状态" prop="status">
          <el-select v-model="form.status" style="width: 100%">
            <el-option
              v-for="item in STATUS_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="优先级" prop="priority">
          <el-select v-model="form.priority" style="width: 100%">
            <el-option
              v-for="item in PRIORITY_OPTIONS"
              :key="item.value"
              :label="item.label"
              :value="item.value"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="截止时间" prop="dueAt">
          <el-date-picker
            v-model="form.dueAt"
            type="datetime"
            placeholder="选择截止时间"
            format="YYYY-MM-DD HH:mm:ss"
            value-format="YYYY-MM-DD HH:mm:ss"
            style="width: 100%"
          />
        </el-form-item>

        <el-form-item>
          <el-button type="primary" @click="handleSubmit">
            {{ isEdit ? '保存修改' : '创建任务' }}
          </el-button>
          <el-button @click="router.back()">取消</el-button>
        </el-form-item>
      </el-form>
    </el-card>
  </div>
</template>

<script setup>
import { ref, reactive, computed, onMounted } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import { useTaskStore } from '@/stores/task'
import { shouldShowNetworkError } from '@/utils/requestError'
import {
  STATUS_OPTIONS,
  PRIORITY_OPTIONS,
  TITLE_MAX_LENGTH,
  DESCRIPTION_MAX_LENGTH
} from '@/constants/task'

const route = useRoute()
const router = useRouter()
const taskStore = useTaskStore()

const formRef = ref(null)
const loading = ref(false)

const isEdit = computed(() => !!route.params.id)
const taskId = computed(() => route.params.id)

const form = reactive({
  title: '',
  description: '',
  status: 'TODO',
  priority: 'MEDIUM',
  dueAt: ''
})

const formRules = {
  title: [
    { required: true, message: '任务标题不能为空', trigger: 'blur' },
    { max: TITLE_MAX_LENGTH, message: `标题长度不能超过${TITLE_MAX_LENGTH}个字符`, trigger: 'blur' }
  ],
  description: [
    { max: DESCRIPTION_MAX_LENGTH, message: `描述长度不能超过${DESCRIPTION_MAX_LENGTH}个字符`, trigger: 'blur' }
  ],
  status: [
    { required: true, message: '请选择任务状态', trigger: 'change' }
  ],
  priority: [
    { required: true, message: '请选择任务优先级', trigger: 'change' }
  ],
  dueAt: [
    { required: true, message: '请选择截止时间', trigger: 'change' }
  ]
}

/** 编辑模式下加载已有任务数据填充表单 */
async function loadTaskData() {
  loading.value = true
  try {
    const res = await taskStore.fetchTask(taskId.value)
    if (res.code === 0) {
      const data = res.data
      form.title = data.title
      form.description = data.description || ''
      form.status = data.status
      form.priority = data.priority
      form.dueAt = data.dueAt
    } else {
      ElMessage.error(res.message || '获取任务数据失败')
      router.push('/tasks')
    }
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      console.error('[TaskEditView] loadTaskData', err)
      ElMessage.error('网络异常，请稍后重试')
    }
    router.push('/tasks')
  } finally {
    loading.value = false
  }
}

/** 校验表单并提交创建或更新请求 */
async function handleSubmit() {
  const valid = await formRef.value.validate().catch(() => false)
  if (!valid) return

  loading.value = true
  try {
    const payload = { ...form }
    const res = isEdit.value
      ? await taskStore.updateTask(taskId.value, payload)
      : await taskStore.createTask(payload)

    if (res.code === 0) {
      ElMessage.success(isEdit.value ? '更新成功' : '创建成功')
      router.push('/tasks')
    } else {
      ElMessage.error(res.message || '操作失败')
    }
  } catch (err) {
    if (shouldShowNetworkError(err)) {
      console.error('[TaskEditView] handleSubmit', err)
      ElMessage.error('网络异常，请稍后重试')
    }
  } finally {
    loading.value = false
  }
}

onMounted(() => {
  if (isEdit.value) {
    loadTaskData()
  }
})
</script>

<style scoped>
.task-edit-container {
  max-width: 700px;
  margin: 0 auto;
}

.page-header {
  margin-bottom: var(--space-4);
}

.page-header__title {
  margin: 0;
  font-size: 24px;
  font-weight: 700;
  letter-spacing: 0.02em;
  color: var(--text);
}

.page-header__hint {
  margin: 6px 0 0;
  font-size: 13px;
  color: var(--text-muted);
}
</style>
