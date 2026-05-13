<template>
  <el-dialog
    :model-value="visible"
    title="转让所有权"
    width="460px"
    :close-on-click-modal="false"
    @update:model-value="$emit('update:visible', $event)"
  >
    <div class="transfer-owner__body">
      <p class="transfer-owner__hint">
        转让后，您将降为 <el-tag size="small" type="warning">Admin</el-tag>，
        目标成员将升为 <el-tag size="small" type="danger">Owner</el-tag>。此操作不可撤销。
      </p>

      <el-form ref="formRef" :model="form" :rules="rules" label-width="100px">
        <el-form-item label="选择新 Owner" prop="newOwnerUserId">
          <el-select
            v-model="form.newOwnerUserId"
            placeholder="请选择当前团队的 Admin"
            style="width: 100%"
          >
            <el-option
              v-for="admin in adminMembers"
              :key="admin.userId"
              :label="admin.username"
              :value="admin.userId"
            />
          </el-select>
        </el-form-item>

        <el-form-item label="确认团队名称" prop="confirmName">
          <el-input
            v-model="form.confirmName"
            placeholder="请输入团队名称以确认转让"
          />
        </el-form-item>
      </el-form>
    </div>

    <template #footer>
      <el-button @click="handleClose">取消</el-button>
      <el-button
        type="danger"
        :loading="loading"
        :disabled="!canSubmit"
        @click="handleSubmit"
      >确认转让</el-button>
    </template>
  </el-dialog>
</template>

<script setup>
import { ref, reactive, computed, watch } from 'vue'
import { ElMessage } from 'element-plus'
import { useTeamStore } from '@/stores/team'
import { shouldShowNetworkError } from '@/utils/requestError'

const props = defineProps({
  visible: { type: Boolean, default: false },
  teamId: { type: [Number, String], required: true },
  members: { type: Array, default: () => [] },
  teamName: { type: String, default: '' }
})

const emit = defineEmits(['update:visible', 'done'])

const teamStore = useTeamStore()
const formRef = ref(null)
const loading = ref(false)

const form = reactive({
  newOwnerUserId: '',
  confirmName: ''
})

const rules = {
  newOwnerUserId: [
    { required: true, message: '请选择新 Owner', trigger: 'change' }
  ],
  confirmName: [
    { required: true, message: '请输入团队名称以确认', trigger: 'blur' }
  ]
}

const adminMembers = computed(() => {
  return props.members.filter(m => {
    const role = (m.role || '').toUpperCase()
    return role === 'ADMIN'
  })
})

const canSubmit = computed(() => {
  return form.newOwnerUserId && form.confirmName === props.teamName
})

watch(() => props.visible, (val) => {
  if (val) {
    form.newOwnerUserId = ''
    form.confirmName = ''
  }
})

const handleSubmit = async () => {
  try {
    await formRef.value.validate()
  } catch {
    return
  }

  if (form.confirmName !== props.teamName) {
    ElMessage.warning('团队名称不匹配，请重新输入')
    return
  }

  try {
    loading.value = true
    await teamStore.transferOwner(props.teamId, form.newOwnerUserId)
    ElMessage.success('所有权已转让')
    emit('done')
    handleClose()
  } catch (error) {
    if (error?.code === 60309) {
      ElMessage.error('转让目标必须是该团队的 Admin')
    } else if (shouldShowNetworkError(error)) {
      ElMessage.error('转让失败，请重试')
    }
  } finally {
    loading.value = false
  }
}

const handleClose = () => {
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

.transfer-owner__body {
  margin-bottom: 8px;
}

.transfer-owner__hint {
  margin: 0 0 16px;
  font-size: 13px;
  line-height: 1.8;
  color: #94a3b8;
}
</style>
